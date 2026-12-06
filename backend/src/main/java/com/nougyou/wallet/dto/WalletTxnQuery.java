package com.nougyou.wallet.dto;

import lombok.Data;

/**
 * 钱包流水分页查询。
 */
@Data
public class WalletTxnQuery {

    private long pageNum = 1;
    private long pageSize = 10;
    /** 1 充值 / 2 消费 / 3 退款 / 4 提现，空表示全部 */
    private Integer type;
}
