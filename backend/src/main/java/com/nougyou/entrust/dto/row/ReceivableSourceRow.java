package com.nougyou.entrust.dto.row;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 可挂账的订单明细：已确认收货、已支付且未全额退款，且尚未生成应收。
 */
@Data
public class ReceivableSourceRow {

    private Long orderItemId;
    private Long orderId;
    private Long entrustId;
    private Long productId;
    private Integer quantity;
    private BigDecimal subtotal;
    private LocalDateTime finishTime;
}
