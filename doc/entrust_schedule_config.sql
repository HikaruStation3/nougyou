/* =================================================================
   委托结算定时任务设置（增量脚本，可重复执行）
   -----------------------------------------------------------------
   接口文档 API-095 备注「实际项目可改为每月 1 号定时任务」，
   因此「每月几号、几点结算」必须能配，不能写死在 application.yml：

   1. entrust_settle_config  单行配置（id 固定 1）
      含自动结算开关、每月结算日、执行时刻、到期自动终止开关、
      上次执行日期与结果（用于「同一天只跑一次」与页面回显）
   2. 默认值：每月 1 号 01:00 自动结算，每天 00:30 扫描到期委托
   3. 后台入口：系统管理 → 委托结算 → 结算设置
   ================================================================= */

CREATE TABLE IF NOT EXISTS `entrust_settle_config` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT  COMMENT '配置ID（固定 1）',
  `settle_enabled`     TINYINT      NOT NULL DEFAULT 1        COMMENT '自动结算开关 1开 0关',
  `settle_day`         TINYINT      NOT NULL DEFAULT 1        COMMENT '每月结算日 1-28',
  `settle_time`        VARCHAR(5)   NOT NULL DEFAULT '01:00'  COMMENT '结算执行时刻 HH:mm',
  `expire_enabled`     TINYINT      NOT NULL DEFAULT 1        COMMENT '到期自动终止开关 1开 0关',
  `expire_time`        VARCHAR(5)   NOT NULL DEFAULT '00:30'  COMMENT '到期扫描时刻 HH:mm',
  `lookback_months`    INT          NOT NULL DEFAULT 12       COMMENT '结算向前回溯月份数',
  `last_settle_date`   DATE                    DEFAULT NULL   COMMENT '上次自动结算执行日',
  `last_settle_result` VARCHAR(500)            DEFAULT NULL   COMMENT '上次自动结算结果摘要',
  `last_expire_date`   DATE                    DEFAULT NULL   COMMENT '上次到期扫描执行日',
  `remark`             VARCHAR(200)            DEFAULT NULL   COMMENT '备注',
  `update_user_id`     BIGINT                  DEFAULT NULL   COMMENT '最后修改人',
  `create_time`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='委托结算定时任务配置（单行）';

INSERT IGNORE INTO `entrust_settle_config`
  (`id`, `settle_enabled`, `settle_day`, `settle_time`, `expire_enabled`, `expire_time`,
   `lookback_months`, `remark`)
VALUES
  (1, 1, 1, '01:00', 1, '00:30', 12,
   '系统初始化默认配置，可在「结算设置」中调整');
