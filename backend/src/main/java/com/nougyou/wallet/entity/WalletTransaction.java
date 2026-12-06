package com.nougyou.wallet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包资金流水，对应 wallet_transaction。只增不改，余额与流水在同一事务内写入。
 */
@Data
@TableName("wallet_transaction")
public class WalletTransaction {

    public static final int TYPE_RECHARGE = 1;
    public static final int TYPE_EXPENSE = 2;
    public static final int TYPE_REFUND = 3;
    public static final int TYPE_WITHDRAW = 4;
    /** 结算收入：委托分成 / 代销分成 / 自营货款到账 */
    public static final int TYPE_INCOME = 5;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String txnNo;
    private Long userId;
    private Integer type;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private String bizType;
    private Long bizId;
    private String remark;
    private LocalDateTime createTime;
}
