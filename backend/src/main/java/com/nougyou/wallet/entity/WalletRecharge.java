package com.nougyou.wallet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 沙箱充值单，对应 wallet_recharge。单号以 RC 开头，支付宝回跳后按单号查单入账。
 * 未配置支付宝时走模拟到账，不生成此表记录。
 */
@Data
@TableName("wallet_recharge")
public class WalletRecharge {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_PAID = 1;
    public static final int STATUS_CLOSED = 2;

    /** 充值单号前缀，AlipayController 据此区分订单与充值 */
    public static final String NO_PREFIX = "RC";

    @TableId(type = IdType.AUTO)
    private Long id;
    private String rechargeNo;
    private Long userId;
    private BigDecimal amount;
    private Integer status;
    private String tradeNo;
    private LocalDateTime createTime;
    private LocalDateTime payTime;
}
