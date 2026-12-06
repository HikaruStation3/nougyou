package com.nougyou.entrust.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 委托结算定时任务执行结果。
 * 既用于后台「立即执行一次」的即时回显，也用于定时日志的统一格式。
 */
@Data
@Builder
public class ScheduleRunVO {

    /** 执行时刻 */
    private String runAt;
    /** 到期自动终止的委托关系条数 */
    private int expired;
    /** 本轮新生成的结算单条数 */
    private int settled;
    /** 跳过的结算单条数（零成交、已结算、按单结算等） */
    private int skipped;
    /** 本轮耗时（毫秒） */
    private long costMs;
    /** 上一轮尚未结束时为 true，本次不重复执行 */
    private boolean busy;
    /** 执行明细，最多保留 30 条 */
    private List<String> details;
}
