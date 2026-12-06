package com.nougyou.wallet.dto;

import java.math.BigDecimal;

/**
 * 沙箱充值查单结果，供支付宝回跳页轮询。
 */
public record RechargeQueryVO(String rechargeNo, BigDecimal amount, Integer status,
                              boolean paid, String tradeNo, String message) {
}
