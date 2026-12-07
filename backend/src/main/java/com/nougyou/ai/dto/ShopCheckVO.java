package com.nougyou.ai.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 店铺经营体检结果。
 * <p>
 * 指标按「该店铺」口径统计（order.farmer_id = shopId），与单品分析口径一致；
 * 建议的接收方固定为该店铺，管理员只在平台侧代为查看。
 *
 * @param shopId       目标店铺（商家账号 id）
 * @param shopName     店铺展示名
 * @param startDate    统计起始日
 * @param endDate      统计结束日
 * @param months       统计跨度（月）
 * @param totalQty     区间销量
 * @param totalAmount  区间销售额
 * @param refundQty    区间退单件数
 * @param refundAmount 区间退款金额
 * @param refundRate   退款金额占销售额比例（%）
 * @param productCount 在售商品数
 * @param stockTotal   库存合计
 * @param turnoverDays 店铺整体库存周转天数（-1 表示无成交无法测算）
 * @param slowCount    滞销商品数（区间无销量且有库存）
 * @param topProducts  销量 Top3 商品
 * @param slowProducts 滞销商品（最多 3 个，按库存倒序）
 * @param sessionId    会话 id，可继续追问
 * @param messageId    回答消息 id
 * @param answer       AI 诊断结论
 * @param tokenCount   消耗 token
 */
public record ShopCheckVO(
        Long shopId,
        String shopName,
        String startDate,
        String endDate,
        int months,
        int totalQty,
        BigDecimal totalAmount,
        int refundQty,
        BigDecimal refundAmount,
        BigDecimal refundRate,
        int productCount,
        int stockTotal,
        long turnoverDays,
        int slowCount,
        List<SalesStatVO> topProducts,
        List<SalesStatVO> slowProducts,
        Long sessionId,
        Long messageId,
        String answer,
        int tokenCount
) {
}
