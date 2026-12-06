package com.nougyou.entrust.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 委托代销应收明细：一笔「已确认收货」的订单明细挂一行，结算时按行核销。
 *
 * <p>引入它的原因：结算支持「商家提前结」之后，按自然月区间汇总会在月末把提前结过的订单再算一次。
 * 逐笔挂账后，结算只汇总 status=0 的行，结完置 1 并记下 settle_id，天然防重复且能追溯到订单。</p>
 */
@Data
@TableName("entrust_receivable")
public class EntrustReceivable {

    /** 0 待分账 */
    public static final int STATUS_PENDING = 0;
    /** 1 已入结算单 */
    public static final int STATUS_SETTLED = 1;
    /** 2 已冲销（全额退款，无款可分） */
    public static final int STATUS_CANCELED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long entrustId;
    private Long orderId;
    private Long orderItemId;
    private Long productId;
    private Long entrustUserId;
    private Long agentUserId;
    private BigDecimal splitRatio;
    private BigDecimal saleAmount;
    private BigDecimal refundAmount;
    private BigDecimal entrustShare;
    private BigDecimal agentShare;
    private Integer status;
    private Long settleId;
    private LocalDateTime finishTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
