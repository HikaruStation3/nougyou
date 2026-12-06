package com.nougyou.wallet.dto;

import java.math.BigDecimal;

/**
 * 充值结果。
 * <p>
 * mock=true 表示当前未配置支付宝，已直接入账；否则 payUrl 是沙箱收银台地址，
 * 前端整页跳转，付款后由 return_url 回到门户。
 */
public record RechargeResultVO(String rechargeNo, BigDecimal amount, boolean mock,
                               String payUrl, BigDecimal balance, boolean sandbox) {
}
