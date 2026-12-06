package com.nougyou.entrust.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nougyou.entrust.dto.row.ReceivableSourceRow;
import com.nougyou.entrust.entity.EntrustReceivable;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface EntrustReceivableMapper extends BaseMapper<EntrustReceivable> {

    /**
     * 找出「已确认收货、已支付未全额退款、尚未挂账」的代销订单明细。
     * pay_status=2 表示整单退款，这类明细不进可结池。
     */
    @Select("SELECT oi.id AS orderItemId, oi.order_id AS orderId, oi.entrust_id AS entrustId, "
            + "oi.product_id AS productId, oi.quantity AS quantity, oi.subtotal AS subtotal, "
            + "o.finish_time AS finishTime "
            + "FROM order_item oi JOIN orders o ON o.id = oi.order_id "
            + "WHERE oi.entrust_id IS NOT NULL AND o.order_status = 3 AND o.pay_status <> 2 "
            + "AND (#{entrustId} IS NULL OR oi.entrust_id = #{entrustId}) "
            + "AND NOT EXISTS (SELECT 1 FROM entrust_receivable r WHERE r.order_item_id = oi.id) "
            + "ORDER BY o.finish_time ASC, oi.id ASC")
    List<ReceivableSourceRow> selectCompletedItems(@Param("entrustId") Long entrustId);

    /** 某条订单明细已完成的售后退款总额 */
    @Select("SELECT IFNULL(SUM(a.refund_amount), 0) FROM after_sale a "
            + "WHERE a.order_item_id = #{orderItemId} AND a.status = 2")
    BigDecimal sumItemRefund(@Param("orderItemId") Long orderItemId);
}
