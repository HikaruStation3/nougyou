package com.nougyou.entrust.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nougyou.common.exception.BusinessException;
import com.nougyou.entrust.dto.ScheduleRunVO;
import com.nougyou.entrust.dto.SettlementVO;
import com.nougyou.entrust.entity.EntrustSale;
import com.nougyou.entrust.entity.EntrustSettleConfig;
import com.nougyou.entrust.entity.EntrustSettlement;
import com.nougyou.entrust.mapper.EntrustSaleMapper;
import com.nougyou.entrust.mapper.EntrustSettlementMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 委托销售定时任务：把原本需要管理员每月手工点的两件事交回系统。
 *
 * <p>1) 到期自动终止：生效中且生效结束日已过的委托关系，状态置为已终止；
 * 2) 周期自动结算：按 settle_cycle 自动生成结算单——按月结上月、按季结上一完整季度，
 * 按单结算（3）不参与周期结算。生成口径与 API-095 完全一致（同一套汇总 SQL 与分成算法），
 * 依靠 (entrust_id, settle_month) 唯一键 + 周期覆盖判断保证重复执行不会重复入账。</p>
 *
 * <p>什么时候跑由库里的 entrust_settle_config 决定（后台「结算设置」可改），
 * 调度器每分钟问一次「到点了吗、今天跑过了吗」，因此改完设置无需重启。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EntrustScheduleService {

    /** 0 待确认 / 1 生效中 / 2 已终止 / 3 已拒绝 */
    private static final int STATUS_ACTIVE = 1;
    private static final int STATUS_TERMINATED = 2;
    /** 1 按月 / 2 按季 / 3 按单 */
    private static final int CYCLE_QUARTERLY = 2;
    private static final int CYCLE_PER_ORDER = 3;
    /** 回显明细最多保留条数，避免一次补算把日志刷爆 */
    private static final int MAX_DETAILS = 30;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final EntrustSaleMapper entrustMapper;
    private final EntrustSettlementMapper settlementMapper;
    private final EntrustService entrustService;
    private final EntrustReceivableService receivableService;
    private final EntrustScheduleConfigService configService;

    /** 同一时刻只允许一轮任务在跑，防止手工触发与定时触发撞车 */
    private final AtomicBoolean running = new AtomicBoolean(false);

    /* ============================================================
     * 入口一：调度器每分钟调用，按库内设置判断该不该跑
     * ============================================================ */

    /**
     * 每分钟由调度器调用一次；不需要事务——两个作业各自幂等，失败下一轮再来。
     */
    public void dispatch(LocalDateTime now) {
        EntrustSettleConfig config = configService.require();
        LocalDate today = now.toLocalDate();
        String hhmm = now.toLocalTime().format(HH_MM);

        // 到期扫描：每天首次到点后执行一次
        if (isOn(config.getExpireEnabled())
                && hhmm.compareTo(config.getExpireTime()) >= 0
                && !today.equals(config.getLastExpireDate())) {
            int expired = expireOverdue(today);
            configService.markExpire(today);
            if (expired > 0) {
                log.info("[委托定时任务] 到期自动终止 {} 条委托关系", expired);
            }
        }

        // 周期结算：每月约定日到点后执行一次
        if (isOn(config.getSettleEnabled()) && isSettleDue(today, hhmm, config)) {
            int lookback = config.getLookbackMonths() == null ? 12 : config.getLookbackMonths();
            SettleResult result = settleDue(today, lookback);
            String summary = String.format("自动执行：新增 %d 条，跳过 %d 条", result.settled(), result.skipped());
            configService.markSettle(today, summary);
            log.info("[委托定时任务] {}（每月 {} 日 {} 触发）", summary, config.getSettleDay(), config.getSettleTime());
            result.details().forEach(detail -> log.info("[委托定时任务] {}", detail));
        }
    }

    /**
     * 是否到了本月该结算的时刻：约定日已过、已到点、且本月的约定日还没执行过。
     * 后端当天没开机也没关系——下次上线后条件仍成立，会把上个月补结出来。
     */
    private boolean isSettleDue(LocalDate today, String hhmm, EntrustSettleConfig config) {
        if (hhmm.compareTo(config.getSettleTime()) < 0) {
            return false;
        }
        int day = Math.min(config.getSettleDay() == null ? 1 : config.getSettleDay(), today.lengthOfMonth());
        LocalDate dueDate = today.withDayOfMonth(day);
        if (today.isBefore(dueDate)) {
            return false;
        }
        LocalDate last = config.getLastSettleDate();
        return last == null || last.isBefore(dueDate);
    }

    private boolean isOn(Integer flag) {
        return flag != null && flag == 1;
    }

    /* ============================================================
     * 入口二：后台「立即执行一次」，忽略时间设置
     * ============================================================ */

    /**
     * 依次执行两个作业并返回本轮汇总；不受「每月几号几点」限制，但同样幂等，可反复点击。
     */
    public ScheduleRunVO runAll() {
        long start = System.currentTimeMillis();
        LocalDate today = LocalDate.now();
        if (!running.compareAndSet(false, true)) {
            return ScheduleRunVO.builder()
                    .runAt(now())
                    .busy(true)
                    .details(List.of("上一轮任务仍在执行，本次跳过"))
                    .build();
        }
        try {
            EntrustSettleConfig config = configService.require();
            int expired = expireOverdue(today);
            int lookback = config.getLookbackMonths() == null ? 12 : config.getLookbackMonths();
            SettleResult result = settleDue(today, lookback);
            long cost = System.currentTimeMillis() - start;
            log.info("[委托定时任务] 手工执行完成：到期终止 {} 条，新增结算单 {} 条，跳过 {} 条，耗时 {} ms",
                    expired, result.settled(), result.skipped(), cost);
            return ScheduleRunVO.builder()
                    .runAt(now())
                    .expired(expired)
                    .settled(result.settled())
                    .skipped(result.skipped())
                    .costMs(cost)
                    .details(result.details())
                    .build();
        } finally {
            running.set(false);
        }
    }

    /* ============================================================
     * 作业一：到期自动终止
     * ============================================================ */

    /**
     * 生效结束日已过（严格早于今天）且仍在生效中的委托关系，自动终止。
     * 结束日留空表示长期有效，不参与终止。逐条更新，个别失败不影响其余，下一轮会重试。
     *
     * @return 本次终止的条数
     */
    public int expireOverdue(LocalDate today) {
        List<EntrustSale> overdue = entrustMapper.selectList(Wrappers.<EntrustSale>lambdaQuery()
                .eq(EntrustSale::getStatus, STATUS_ACTIVE)
                .isNotNull(EntrustSale::getEndDate)
                .lt(EntrustSale::getEndDate, today)
                .orderByAsc(EntrustSale::getId));
        for (EntrustSale entrust : overdue) {
            entrust.setStatus(STATUS_TERMINATED);
            entrust.setAgreementDesc(appendDesc(entrust.getAgreementDesc(),
                    "[系统] 委托有效期至 " + entrust.getEndDate() + "，到期自动终止"));
            entrustMapper.updateById(entrust);
            log.info("[委托定时任务] 到期自动终止 {}（商品 ID {}）", entrust.getEntrustNo(), entrust.getProductId());
        }
        return overdue.size();
    }

    /* ============================================================
     * 作业二：按结算周期自动生成结算单
     * ============================================================ */

    /**
     * 扫描所有生效中 / 已终止的委托关系，把「应结未结」的周期补出结算单。
     *
     * <p>只处理已经结束的周期（上月、上季度），当月与当季永不结算；零成交周期不生成空单据；
     * 已存在同周期单据（无论是定时还是管理员手工生成）一律跳过，保证幂等。</p>
     *
     * @param lookbackMonths 向前回溯的月份数，超出部分不再补算
     */
    public SettleResult settleDue(LocalDate today, int lookbackMonths) {
        YearMonth current = YearMonth.from(today);
        YearMonth floor = current.minusMonths(Math.max(lookbackMonths, 1));
        // 先把「已确认收货但还没挂账」的明细补齐，后面按行核销；重复执行由唯一键兜底
        receivableService.sync(null);
        List<EntrustSale> relations = entrustMapper.selectList(Wrappers.<EntrustSale>lambdaQuery()
                .in(EntrustSale::getStatus, STATUS_ACTIVE, STATUS_TERMINATED)
                .isNotNull(EntrustSale::getStartDate)
                .orderByAsc(EntrustSale::getId));

        int settled = 0;
        int skipped = 0;
        int zeroBusiness = 0;
        List<String> details = new ArrayList<>();

        for (EntrustSale relation : relations) {
            Integer cycle = relation.getSettleCycle();
            if (cycle != null && cycle == CYCLE_PER_ORDER) {
                skipped++;
                addDetail(details, "跳过 " + relation.getEntrustNo() + "：按单结算，不参与周期结算");
                continue;
            }
            List<Period> periods;
            if (cycle != null && cycle == CYCLE_QUARTERLY) {
                periods = quarterlyPeriods(relation.getStartDate(), current, floor);
            } else {
                // 按月（1）与历史脏值一律按按月处理，宁可多算一次也不漏结
                periods = monthlyPeriods(relation.getStartDate(), current, floor);
            }
            for (Period period : periods) {
                if (!entrustService.hasBusiness(relation.getId(), period.fromMonth(), period.toMonth())) {
                    zeroBusiness++;
                    continue;
                }
                try {
                    SettlementVO vo = entrustService.settleRange(
                            relation.getId(), period.label(), period.fromMonth(), period.toMonth());
                    settled++;
                    addDetail(details, String.format("%s %s 结算 ￥%s（委托方 ￥%s / 受托方 ￥%s）",
                            relation.getEntrustNo(), period.label(), vo.getSaleAmount(),
                            vo.getEntrustIncome(), vo.getAgentIncome()));
                } catch (BusinessException | DataIntegrityViolationException e) {
                    skipped++;
                    addDetail(details, "跳过 " + relation.getEntrustNo() + " " + period.label() + "：" + e.getMessage());
                }
            }
        }

        if (zeroBusiness > 0) {
            addDetail(details, "另有 " + zeroBusiness + " 个周期零成交，未生成空结算单");
        }
        return new SettleResult(settled, skipped, List.copyOf(details));
    }

    /** 单轮结算结果 */
    public record SettleResult(int settled, int skipped, List<String> details) {
    }

    /* ============================================================
     * 周期推算
     * ============================================================ */

    /** 一个待结算周期：label 为单据上的标识，fromMonth / toMonth 为汇总区间（含首尾月） */
    private record Period(String label, String fromMonth, String toMonth) {
    }

    /**
     * 按月结算：从关系起始月（不早于回溯下限）逐月推到上月。
     */
    private List<Period> monthlyPeriods(LocalDate startDate, YearMonth current, YearMonth floor) {
        YearMonth start = YearMonth.from(startDate);
        if (start.isBefore(floor)) {
            start = floor;
        }
        YearMonth end = current.minusMonths(1);
        List<Period> periods = new ArrayList<>();
        for (YearMonth month = start; !month.isAfter(end); month = month.plusMonths(1)) {
            String label = month.toString();
            periods.add(new Period(label, label, label));
        }
        return periods;
    }

    /**
     * 按季结算：从关系起始月所在季度推到最近一个已完整结束的季度。
     * 单据标识用 yyyy-Qn，汇总区间为该季度首月到末月。
     */
    private List<Period> quarterlyPeriods(LocalDate startDate, YearMonth current, YearMonth floor) {
        YearMonth start = YearMonth.from(startDate);
        if (start.isBefore(floor)) {
            start = floor;
        }
        YearMonth firstMonth = YearMonth.of(start.getYear(), (start.getMonthValue() - 1) / 3 * 3 + 1);
        YearMonth lastFinishedMonth = current.minusMonths(1);
        List<Period> periods = new ArrayList<>();
        for (YearMonth quarterStart = firstMonth; ; quarterStart = quarterStart.plusMonths(3)) {
            YearMonth quarterEnd = quarterStart.plusMonths(2);
            if (quarterEnd.isAfter(lastFinishedMonth)) {
                break;
            }
            int quarter = (quarterStart.getMonthValue() - 1) / 3 + 1;
            periods.add(new Period(quarterStart.getYear() + "-Q" + quarter,
                    quarterStart.toString(), quarterEnd.toString()));
        }
        return periods;
    }

    /* ============================================================
     * 内部工具
     * ============================================================ */

    private void addDetail(List<String> details, String detail) {
        if (details.size() < MAX_DETAILS) {
            details.add(detail);
        }
    }

    /** 与 EntrustService 保持一致：追加说明并压到 500 字以内 */
    private String appendDesc(String origin, String suffix) {
        String merged = origin == null || origin.isBlank() ? suffix : origin + "；" + suffix;
        return merged.length() > 500 ? merged.substring(0, 500) : merged;
    }

    private String now() {
        return LocalDateTime.now().format(DATE_TIME);
    }
}
