package com.nougyou.wallet.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 提现入参。account 仅作展示与备注，模拟提现不校验真实支付宝账号。
 */
@Data
public class WithdrawForm {

    @NotNull(message = "请输入提现金额")
    @DecimalMin(value = "1.00", message = "单笔提现不能少于 1 元")
    private BigDecimal amount;

    /** 提现去向，如支付宝账号；演示环境不校验 */
    private String account;
}
