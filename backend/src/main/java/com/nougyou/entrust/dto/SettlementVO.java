package com.nougyou.entrust.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 委托结算单出参（API-094 / API-095）。
 */
@Data
@Builder
public class SettlementVO {

    private String id;
    private String entrustId;
    private String entrustNo;
    private String productName;
    /** yyyy-MM；季结为 yyyy-Qn */
    private String settleMonth;
    /** 1 周期结算 / 2 提前结算 */
    private Integer settleType;
    private Integer settleSeq;
    private Integer saleQty;
    private BigDecimal saleAmount;
    private Integer refundQty;
    private BigDecimal refundAmount;
    private BigDecimal entrustIncome;
    private BigDecimal agentIncome;
    /** 0 待结算 / 1 已结算 */
    private Integer status;
    /** 0 待入账 / 1 已入钱包 */
    private Integer payStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime settleTime;
}
