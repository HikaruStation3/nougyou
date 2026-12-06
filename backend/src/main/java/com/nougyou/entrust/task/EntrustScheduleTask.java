package com.nougyou.entrust.task;

import com.nougyou.entrust.service.EntrustScheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 委托销售定时任务调度器（依赖启动类上的 @EnableScheduling）。
 *
 * <p>调度时间不写死在 cron 里，而是每分钟问一次库里的 entrust_settle_config：
 * 「到期扫描到点了吗」「本月结算日到点了吗」「今天是不是已经跑过了」。
 * 这样后台「结算设置」改完立即生效，既不用重启，也不用重新注册触发器。</p>
 *
 * <p>关闭方式：<code>nougyou.entrust.schedule.enabled=false</code>（环境变量 ENTRUST_SCHEDULE_ENABLED=false），
 * 这是部署级总闸；只想停业务，在后台页面上关开关即可。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "nougyou.entrust.schedule", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class EntrustScheduleTask {

    private final EntrustScheduleService scheduleService;

    /**
     * 每分钟对一次表：由 EntrustScheduleService 按库内配置决定本轮做不做、做什么。
     */
    @Scheduled(cron = "${nougyou.entrust.schedule.tick-cron:0 * * * * ?}")
    public void tick() {
        try {
            scheduleService.dispatch(LocalDateTime.now());
        } catch (Exception e) {
            // 定时任务异常必须自己吞掉，否则异常会打断后续调度
            log.error("[委托定时任务] 本轮调度执行失败，下一分钟重试", e);
        }
    }
}
