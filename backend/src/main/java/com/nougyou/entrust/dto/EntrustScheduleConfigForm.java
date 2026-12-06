package com.nougyou.entrust.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 委托结算设置入参。
 */
@Data
public class EntrustScheduleConfigForm {

    @NotNull(message = "请选择是否开启自动结算")
    private Boolean settleEnabled;

    @NotNull(message = "请选择每月结算日")
    @Min(value = 1, message = "结算日需在 1-28 之间")
    @Max(value = 28, message = "结算日需在 1-28 之间")
    private Integer settleDay;

    @NotBlank(message = "请选择结算执行时刻")
    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "结算执行时刻格式应为 HH:mm")
    private String settleTime;

    @NotNull(message = "请选择是否开启到期自动终止")
    private Boolean expireEnabled;

    @NotBlank(message = "请选择到期扫描时刻")
    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "到期扫描时刻格式应为 HH:mm")
    private String expireTime;

    @Min(value = 1, message = "回溯月份需在 1-36 之间")
    @Max(value = 36, message = "回溯月份需在 1-36 之间")
    private Integer lookbackMonths;

    /** 备注：选填，最长 200 字，用于记录这套设置的用途 / 调整原因 */
    @Size(max = 200, message = "备注最长 200 字")
    private String remark;

    /**
     * 是否在保存的同时清空「今日已执行」标记。
     *
     * <p>前端「重置今日标记」不再单独调接口，而是打上这个标记随保存一起提交：
     * 先写新时刻、再清记录，同一事务完成，避免"重置后、保存前"被旧时刻抢跑一次。</p>
     */
    private Boolean resetToday;
}
