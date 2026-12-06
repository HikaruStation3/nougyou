/* =================================================================
   我的钱包模块（增量脚本，可重复执行）
   -----------------------------------------------------------------
   1. user_wallet          账户余额（一人一条）
   2. wallet_transaction   资金流水（只增不改）
   3. wallet_recharge      沙箱充值单（未配置支付宝时走模拟到账，不落此表）
   4. 权限点 wallet:view / wallet:recharge / wallet:withdraw
   5. 演示账号初始余额
   ================================================================= */

CREATE TABLE IF NOT EXISTS `user_wallet` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '钱包ID',
  `user_id`        BIGINT        NOT NULL                COMMENT '用户ID',
  `balance`        DECIMAL(12,2) NOT NULL DEFAULT 0      COMMENT '可用余额',
  `total_recharge` DECIMAL(12,2) NOT NULL DEFAULT 0      COMMENT '累计充值',
  `total_expense`  DECIMAL(12,2) NOT NULL DEFAULT 0      COMMENT '累计消费（含提现）',
  `total_income`   DECIMAL(12,2) NOT NULL DEFAULT 0      COMMENT '累计收入（结算入账）',
  `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_wallet_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户钱包账户';

CREATE TABLE IF NOT EXISTS `wallet_transaction` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '流水ID',
  `txn_no`         VARCHAR(32)   NOT NULL                COMMENT '流水号',
  `user_id`        BIGINT        NOT NULL                COMMENT '用户ID',
  `type`           TINYINT       NOT NULL                COMMENT '类型 1充值 2消费 3退款 4提现 5结算收入',
  `amount`         DECIMAL(12,2) NOT NULL                COMMENT '变动金额（正数）',
  `balance_before` DECIMAL(12,2) NOT NULL                COMMENT '变动前余额',
  `balance_after`  DECIMAL(12,2) NOT NULL                COMMENT '变动后余额',
  `biz_type`       VARCHAR(32)            DEFAULT NULL   COMMENT '业务类型 ORDER/AFTER_SALE/RECHARGE/WITHDRAW',
  `biz_id`         BIGINT                 DEFAULT NULL   COMMENT '业务ID',
  `remark`         VARCHAR(255)           DEFAULT NULL   COMMENT '备注',
  `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wallet_txn_no` (`txn_no`),
  KEY `idx_wallet_txn_user_time` (`user_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包资金流水';

CREATE TABLE IF NOT EXISTS `wallet_recharge` (
  `id`           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '充值单ID',
  `recharge_no`  VARCHAR(32)   NOT NULL                COMMENT '充值单号（RC 前缀）',
  `user_id`      BIGINT        NOT NULL                COMMENT '用户ID',
  `amount`       DECIMAL(10,2) NOT NULL                COMMENT '充值金额',
  `status`       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态 0待支付 1已到账 2已关闭',
  `trade_no`     VARCHAR(64)            DEFAULT NULL   COMMENT '支付宝交易号',
  `create_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `pay_time`     DATETIME               DEFAULT NULL   COMMENT '到账时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wallet_recharge_no` (`recharge_no`),
  KEY `idx_wallet_recharge_user` (`user_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包充值单（支付宝沙箱）';

/* ------------------ 权限点 ------------------ */
INSERT IGNORE INTO `sys_permission` (`parent_id`,`name`,`code`,`type`,`sort`) VALUES
(0, '查看钱包', 'wallet:view',     'BUTTON', 115),
(0, '钱包充值', 'wallet:recharge', 'BUTTON', 116),
(0, '钱包提现', 'wallet:withdraw', 'BUTTON', 117);

INSERT IGNORE INTO `sys_role_permission` (`role_id`,`permission_id`)
SELECT r.`id`, p.`id`
FROM `sys_role` r
JOIN `sys_permission` p ON p.`code` IN ('wallet:view','wallet:recharge','wallet:withdraw')
WHERE r.`code` IN ('BUYER','FARMER');

/* ------------------ 演示余额：买家 200，商家 100，已有账户不覆盖 ------------------ */
INSERT IGNORE INTO `user_wallet` (`user_id`,`balance`,`total_recharge`,`total_expense`)
SELECT u.`id`, 200.00, 200.00, 0.00
FROM `sys_user` u
JOIN `sys_role` r ON r.`id` = u.`role_id`
WHERE r.`code` = 'BUYER';

INSERT IGNORE INTO `user_wallet` (`user_id`,`balance`,`total_recharge`,`total_expense`)
SELECT u.`id`, 100.00, 100.00, 0.00
FROM `sys_user` u
JOIN `sys_role` r ON r.`id` = u.`role_id`
WHERE r.`code` = 'FARMER';

/* 初始体验金流水：便于钱包页一打开就有记录，按用户去重 */
INSERT IGNORE INTO `wallet_transaction`
(`txn_no`,`user_id`,`type`,`amount`,`balance_before`,`balance_after`,`biz_type`,`biz_id`,`remark`)
SELECT CONCAT('WT', DATE_FORMAT(NOW(), '%Y%m%d'), LPAD(w.`user_id`, 8, '0')),
       w.`user_id`, 1, w.`total_recharge`, 0.00, w.`total_recharge`, 'INIT', NULL, '新用户体验金'
FROM `user_wallet` w
WHERE w.`total_recharge` > 0;
