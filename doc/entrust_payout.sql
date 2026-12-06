/* =================================================================
   委托销售资金改造：逐笔挂账 + 出单即入账 + 提前结算
   -----------------------------------------------------------------
   执行一次即可（ALTER 语句不可重复执行）：
     mysql -uroot -p nougyou < doc/entrust_payout.sql

   改造要点：
   1. entrust_receivable  每笔「确认收货」的代销订单明细挂一条应收，
      退款在结算前只改这一行，结算时按行核销，天然防重复、可追溯到订单；
   2. entrust_settlement  增加结算类型与序号，支持同月「周期 + 提前」两张单；
   3. wallet_transaction  增加 5=结算收入，user_wallet 增加累计收入。
   ================================================================= */

/* ------------------ 一、逐笔应收明细 ------------------ */
CREATE TABLE IF NOT EXISTS `entrust_receivable` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '应收明细ID',
  `entrust_id`      BIGINT        NOT NULL                COMMENT '委托关系ID',
  `order_id`        BIGINT        NOT NULL                COMMENT '订单ID',
  `order_item_id`   BIGINT        NOT NULL                COMMENT '订单明细ID',
  `product_id`      BIGINT                 DEFAULT NULL   COMMENT '商品ID',
  `entrust_user_id` BIGINT        NOT NULL                COMMENT '委托方（收分成）',
  `agent_user_id`   BIGINT        NOT NULL                COMMENT '受托方（收分成）',
  `split_ratio`     DECIMAL(5,2)  NOT NULL DEFAULT 0      COMMENT '受托方分成比例%',
  `sale_amount`     DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '明细销售额（未扣退款）',
  `refund_amount`   DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '已完成售后退款',
  `entrust_share`   DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '委托方应得',
  `agent_share`     DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '受托方应得',
  `status`          TINYINT       NOT NULL DEFAULT 0      COMMENT '0待分账 1已入结算单 2已冲销',
  `settle_id`       BIGINT                 DEFAULT NULL   COMMENT '所属结算单ID',
  `finish_time`     DATETIME               DEFAULT NULL   COMMENT '确认收货时间',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_receivable_item` (`order_item_id`),
  KEY `idx_receivable_entrust` (`entrust_id`, `status`),
  KEY `idx_receivable_finish` (`finish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='委托代销应收明细（逐笔挂账，FR-024/025）';

/* ------------------ 二、结算单扩展 ------------------ */
ALTER TABLE `entrust_settlement`
  ADD COLUMN `settle_type` TINYINT NOT NULL DEFAULT 1 COMMENT '1周期结算 2提前结算' AFTER `settle_month`,
  ADD COLUMN `settle_seq`  INT     NOT NULL DEFAULT 1 COMMENT '同月同类型序号'         AFTER `settle_type`,
  ADD COLUMN `pay_status`  TINYINT NOT NULL DEFAULT 1 COMMENT '0待入账 1已入账'        AFTER `status`,
  ADD COLUMN `pay_time`    DATETIME         DEFAULT NULL COMMENT '钱包入账时间'        AFTER `pay_status`,
  DROP INDEX `uk_entrust_month`,
  ADD UNIQUE KEY `uk_entrust_period` (`entrust_id`, `settle_month`, `settle_type`, `settle_seq`);

/* ------------------ 三、钱包收入 ------------------ */
ALTER TABLE `user_wallet`
  ADD COLUMN `total_income` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '累计收入（结算入账）' AFTER `total_expense`;

ALTER TABLE `wallet_transaction`
  MODIFY COLUMN `type` TINYINT NOT NULL COMMENT '类型 1充值 2消费 3退款 4提现 5结算收入',
  MODIFY COLUMN `biz_type` VARCHAR(32) DEFAULT NULL COMMENT '业务类型 ORDER/AFTER_SALE/RECHARGE/WITHDRAW/ENTRUST_SETTLE';
