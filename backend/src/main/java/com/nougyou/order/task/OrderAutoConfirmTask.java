package com.nougyou.order.task;

import com.nougyou.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 订单时效任务（依赖启动类上的 @EnableScheduling）。
 *
 * <p>两件事：1) 发货 N 天买家未确认收货 → 自动完成，钱才好结算；
 * 2) 付款 N 天商家未发货 → 自动取消并退款，别把买家的钱一直压在平台。</p>
 *
 * <p>默认每天 00:40 执行（排在委托结算 01:00 之前）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "nougyou.order.auto-confirm", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class OrderAutoConfirmTask {

    private final OrderService orderService;

    /** 发货后多少天自动确认收货 */
    @Value("${nougyou.order.auto-confirm.days:7}")
    private int days;

    /** 付款后多少天商家仍未发货，则自动取消并退款 */
    @Value("${nougyou.order.auto-confirm.cancel-days:7}")
    private int cancelDays;

    @Scheduled(cron = "${nougyou.order.auto-confirm.cron:0 40 0 * * ?}")
    public void run() {
        try {
            int canceled = orderService.autoCancelUnshipped(cancelDays);
            if (canceled > 0) {
                log.info("[订单定时任务] 付款满 {} 天未发货，自动取消并退款 {} 单", cancelDays, canceled);
            }
            int count = orderService.autoConfirmReceived(days);
            if (count > 0) {
                log.info("[订单定时任务] 发货满 {} 天未确认收货，自动完成 {} 单", days, count);
            }
        } catch (Exception e) {
            log.error("[订单定时任务] 自动确认收货 / 超时取消执行失败，明天重试", e);
        }
    }
}
