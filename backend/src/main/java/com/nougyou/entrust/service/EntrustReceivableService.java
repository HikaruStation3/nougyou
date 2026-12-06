package com.nougyou.entrust.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nougyou.entrust.dto.row.ReceivableSourceRow;
import com.nougyou.entrust.entity.EntrustReceivable;
import com.nougyou.entrust.entity.EntrustSale;
import com.nougyou.entrust.mapper.EntrustReceivableMapper;
import com.nougyou.entrust.mapper.EntrustSaleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 委托代销应收明细：把「已确认收货」的订单逐笔挂成待分账款，结算时按行核销。
 *
 * <p>为什么不用「按自然月区间汇总」：商家支持提前结算后，同一笔订单可能在月中被提前结掉、
 * 月末又被区间汇总再算一次。逐笔挂账后每行只能核销一次（status 0 → 1），提前结与周期结天然不重叠。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EntrustReceivableService {

    private final EntrustReceivableMapper receivableMapper;
    private final EntrustSaleMapper entrustMapper;

    /**
     * 补齐应收明细：已确认收货但还没挂账的明细生成一行；已有待分账行按退款情况刷新金额。
     *
     * @param entrustId 指定关系；传 null 表示全部关系
     * @return 新挂账行数
     */
    public int sync(Long entrustId) {
        List<ReceivableSourceRow> rows = receivableMapper.selectCompletedItems(entrustId);
        if (rows.isEmpty()) {
            return 0;
        }
        Map<Long, EntrustSale> relations = new HashMap<>();
        int created = 0;
        for (ReceivableSourceRow row : rows) {
            EntrustSale relation = relations.computeIfAbsent(row.getEntrustId(),
                    id -> entrustMapper.selectById(id));
            if (relation == null) {
                continue;
            }
            EntrustReceivable receivable = build(row, relation);
            try {
                receivableMapper.insert(receivable);
                created++;
            } catch (DuplicateKeyException ignored) {
                // 并发或重复扫描，唯一键兜底
            }
        }
        return created;
    }

    /**
     * 刷新尚未结算的应收：订单在挂账后发生售后退款的，结算前按最新退款额重算净额与双方分成。
     * 全额退款的行直接置为「已冲销」，不会进入结算单。
     */
    public int refreshPending(Long entrustId) {
        List<EntrustReceivable> pending = receivableMapper.selectList(
                Wrappers.<EntrustReceivable>lambdaQuery()
                        .eq(EntrustReceivable::getStatus, EntrustReceivable.STATUS_PENDING)
                        .eq(entrustId != null, EntrustReceivable::getEntrustId, entrustId));
        int changed = 0;
        for (EntrustReceivable receivable : pending) {
            BigDecimal refund = receivableMapper.sumItemRefund(receivable.getOrderItemId());
            BigDecimal net = money(receivable.getSaleAmount()).subtract(money(refund));
            if (net.signum() < 0) {
                net = BigDecimal.ZERO;
            }
            BigDecimal agentShare = net.multiply(money(receivable.getSplitRatio()))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            EntrustReceivable patch = new EntrustReceivable();
            patch.setId(receivable.getId());
            patch.setRefundAmount(money(refund));
            patch.setAgentShare(agentShare);
            patch.setEntrustShare(net.subtract(agentShare));
            patch.setStatus(net.signum() <= 0 ? EntrustReceivable.STATUS_CANCELED
                    : EntrustReceivable.STATUS_PENDING);
            receivableMapper.updateById(patch);
            changed++;
        }
        return changed;
    }

    /**
     * 取区间内待分账的明细（按确认收货时间归属区间）。
     */
    public List<EntrustReceivable> pending(Long entrustId, LocalDate from, LocalDate to) {
        List<EntrustReceivable> list = receivableMapper.selectList(
                Wrappers.<EntrustReceivable>lambdaQuery()
                        .eq(EntrustReceivable::getEntrustId, entrustId)
                        .eq(EntrustReceivable::getStatus, EntrustReceivable.STATUS_PENDING)
                        .ge(EntrustReceivable::getFinishTime, from.atStartOfDay())
                        .lt(EntrustReceivable::getFinishTime, to.plusDays(1).atStartOfDay())
                        .orderByAsc(EntrustReceivable::getId));
        return new ArrayList<>(list);
    }

    /** 把核销过的明细挂到结算单上，之后不会再被任何一次结算扫到 */
    public void markSettled(List<EntrustReceivable> rows, Long settleId) {
        for (EntrustReceivable row : rows) {
            EntrustReceivable patch = new EntrustReceivable();
            patch.setId(row.getId());
            patch.setStatus(EntrustReceivable.STATUS_SETTLED);
            patch.setSettleId(settleId);
            receivableMapper.updateById(patch);
        }
    }

    private EntrustReceivable build(ReceivableSourceRow row, EntrustSale relation) {
        BigDecimal sale = money(row.getSubtotal());
        BigDecimal refund = money(receivableMapper.sumItemRefund(row.getOrderItemId()));
        BigDecimal net = sale.subtract(refund);
        if (net.signum() < 0) {
            net = BigDecimal.ZERO;
        }
        BigDecimal ratio = money(relation.getSplitRatio());
        BigDecimal agentShare = net.multiply(ratio).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        EntrustReceivable receivable = new EntrustReceivable();
        receivable.setEntrustId(row.getEntrustId());
        receivable.setOrderId(row.getOrderId());
        receivable.setOrderItemId(row.getOrderItemId());
        receivable.setProductId(row.getProductId());
        receivable.setEntrustUserId(relation.getEntrustUserId());
        receivable.setAgentUserId(relation.getAgentUserId());
        receivable.setSplitRatio(ratio);
        receivable.setSaleAmount(sale);
        receivable.setRefundAmount(refund);
        receivable.setAgentShare(agentShare);
        receivable.setEntrustShare(net.subtract(agentShare));
        receivable.setStatus(net.signum() <= 0 ? EntrustReceivable.STATUS_CANCELED
                : EntrustReceivable.STATUS_PENDING);
        receivable.setFinishTime(row.getFinishTime());
        return receivable;
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
