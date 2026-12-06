package com.nougyou.entrust.mapper;

import com.nougyou.entrust.dto.EntrustStatVO;
import com.nougyou.entrust.dto.row.SettlementSumRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 委托统计相关查询：实时统计走视图，结算单按月 / 按季区间汇总订单与退款。
 * 月份统一用 yyyy-MM 字符串描述，BETWEEN 依赖其字典序与时间序一致。
 */
@Mapper
public interface EntrustReferenceMapper {

    /**
     * API-093 委托销售统计，数据源为 v_entrust_sale_stat。
     */
    @Select("SELECT * FROM v_entrust_sale_stat WHERE entrust_id = #{entrustId}")
    EntrustStatVO findStat(@Param("entrustId") Long entrustId);

    /**
     * 指定区间（含首尾月）的代销销量与销售额：只认**已完成**订单（order_status = 3）。
     * 结算单是打款凭据，未发货 / 未收货的钱不参与分成。
     * 单月结算传同一个月份即可，季度结算传季度首月与末月。
     */
    @Select("SELECT IFNULL(SUM(oi.quantity), 0) AS qty, IFNULL(SUM(oi.subtotal), 0) AS amount "
            + "FROM order_item oi JOIN orders o ON o.id = oi.order_id "
            + "WHERE oi.entrust_id = #{entrustId} AND o.pay_status = 1 AND o.order_status = 3 "
            + "AND DATE_FORMAT(o.create_time, '%Y-%m') BETWEEN #{fromMonth} AND #{toMonth}")
    SettlementSumRow sumRangeSale(@Param("entrustId") Long entrustId,
                                  @Param("fromMonth") String fromMonth,
                                  @Param("toMonth") String toMonth);

    /**
     * 指定区间（含首尾月）的退单件数与退款金额：已完成（status=2）的售后单，
     * 且订单本身仍是「已完成」——订单被作废/取消时销售与退款一起不计，避免净额为负。
     */
    @Select("SELECT IFNULL(SUM(oi.quantity), 0) AS qty, IFNULL(SUM(a.refund_amount), 0) AS amount "
            + "FROM after_sale a JOIN order_item oi ON oi.id = a.order_item_id "
            + "JOIN orders o ON o.id = oi.order_id AND o.order_status = 3 "
            + "WHERE oi.entrust_id = #{entrustId} AND a.status = 2 "
            + "AND DATE_FORMAT(a.create_time, '%Y-%m') BETWEEN #{fromMonth} AND #{toMonth}")
    SettlementSumRow sumRangeRefund(@Param("entrustId") Long entrustId,
                                    @Param("fromMonth") String fromMonth,
                                    @Param("toMonth") String toMonth);
}
