package com.nougyou.entrust.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 委托结算定时任务配置（单行配置，id 固定为 1）。
 *
 * <p>接口文档 API-095 备注「实际项目可改为每月 1 号定时任务」，因此调度时间不能写死在配置文件里，
 * 统一存库并由后台「结算设置」维护：管理员改完即生效，不用重启。</p>
 */
@Data
@TableName("entrust_settle_config")
public class EntrustSettleConfig {

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 自动结算开关：1 开 / 0 关 */
    private Integer settleEnabled;
    /** 每月结算日（1-28，避开月末缺号） */
    private Integer settleDay;
    /** 结算执行时刻 HH:mm */
    private String settleTime;
    /** 到期自动终止开关：1 开 / 0 关 */
    private Integer expireEnabled;
    /** 到期扫描时刻 HH:mm */
    private String expireTime;
    /** 结算向前回溯的月份数 */
    private Integer lookbackMonths;
    /** 上次自动结算执行日，用于「同一天只跑一次」 */
    private LocalDate lastSettleDate;
    /** 上次自动结算结果摘要 */
    private String lastSettleResult;
    /** 上次到期扫描执行日 */
    private LocalDate lastExpireDate;
    private String remark;
    private Long updateUserId;
    private LocalDateTime createTime;
    /** 每次更新都交给数据库取当前时间，避免把读出来的旧值原样写回 */
    @TableField(update = "now()")
    private LocalDateTime updateTime;
}
