package com.nougyou.wallet.dto;

import java.math.BigDecimal;

/**
 * 钱包概览。
 */
public record WalletVO(Long userId, BigDecimal balance, BigDecimal totalRecharge, BigDecimal totalExpense,
                       BigDecimal totalIncome) {
}
