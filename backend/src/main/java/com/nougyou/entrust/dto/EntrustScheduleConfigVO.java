package com.nougyou.entrust.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 委托结算设置回显（后台「结算设置」弹窗）。
 */
@Data
@Builder
public class EntrustScheduleConfigVO {

    /** 自动结算开关 */
    private boolean settleEnabled;
    /** 每月结算日，1-28 */
    private Integer settleDay;
    /** 结算执行时刻 HH:mm */
    private String settleTime;
    /** 到期自动终止开关 */
    private boolean expireEnabled;
    /** 到期扫描时刻 HH:mm */
    private String expireTime;
    /** 结算向前回溯月份数 */
    private Integer lookbackMonths;
    /** 上次自动结算执行日 yyyy-MM-dd */
    private String lastSettleDate;
    /** 上次自动结算结果摘要 */
    private String lastSettleResult;
    /** 上次到期扫描执行日 yyyy-MM-dd */
    private String lastExpireDate;
    /** 备注（管理员自填，可为空） */
    private String remark;
    /** 配置最后修改时间 yyyy-MM-dd HH:mm:ss */
    private String updateTime;
    /** 部署总闸：nougyou.entrust.schedule.enabled，关闭时页面上的开关不会真的生效 */
    private boolean masterEnabled;
}
