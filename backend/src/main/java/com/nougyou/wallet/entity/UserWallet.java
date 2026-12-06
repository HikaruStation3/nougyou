package com.nougyou.wallet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户钱包账户，对应 user_wallet。一个用户一条，余额变动全部走资金流水。
 */
@Data
@TableName("user_wallet")
public class UserWallet {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private BigDecimal balance;
    private BigDecimal totalRecharge;
    private BigDecimal totalExpense;
    /** 累计收入：委托分成、代销分成、自营货款等结算入账 */
    private BigDecimal totalIncome;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
