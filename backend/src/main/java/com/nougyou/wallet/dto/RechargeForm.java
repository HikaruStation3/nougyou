package com.nougyou.wallet.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 充值入参：单笔 1~1000 元，模拟/沙箱共用。
 */
@Data
public class RechargeForm {

    @NotNull(message = "请输入充值金额")
    @DecimalMin(value = "1.00", message = "单笔充值不能少于 1 元")
    @DecimalMax(value = "1000.00", message = "单笔充值不能超过 1000 元")
    private BigDecimal amount;
}
