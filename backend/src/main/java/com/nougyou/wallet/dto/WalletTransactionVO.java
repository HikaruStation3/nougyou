package com.nougyou.wallet.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包流水。typeName 由后端翻译，前端不再维护一份枚举。
 */
public record WalletTransactionVO(Long id, String txnNo, Integer type, String typeName,
                                  BigDecimal amount, BigDecimal balanceBefore, BigDecimal balanceAfter,
                                  String bizType, String remark, LocalDateTime createTime) {
}
