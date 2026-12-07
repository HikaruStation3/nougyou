/* =================================================================
   钟山镇扶贫助农系统 · 数据库初始化脚本
   -----------------------------------------------------------------
   需求依据：钟山镇扶贫助农系统需求表.xlsx
             （功能需求 FR-001 ~ FR-039 / 非功能需求 NFR-008 RBAC）
   技术栈  ：Java + SpringBoot + MyBatis-Plus + MySQL 8.0
   字符集  ：utf8mb4 / InnoDB
   内容    ：35 张业务表 + 1 个统计视图（**仅结构**）
             演示数据见同目录 backup_data.sql，两者配合使用
   执行方式：Navicat 中打开本文件直接运行，或
             mysql -u root -p --default-character-set=utf8mb4 < zhongshan_farm_init.sql
   -----------------------------------------------------------------
   表清单与需求映射
     一、权限体系    sys_dept / sys_role / sys_user
                     sys_permission / sys_role_permission      FR-001/029/039, NFR-008
                     （与后端 com.nougyou 现有 RBAC 实现保持一致）
     二、入驻审核    farmer_apply                              FR-013 / FR-033
     三、内容资讯    cms_policy / cms_news                     FR-003/004/015/030
     四、扶贫项目    farm_project                              FR-005/016/034
     五、农产品      product_category / product / cart         FR-006/017
     六、订单交易    orders / order_item                       FR-007/018
     七、售后服务    after_sale                                FR-008/019
     八、沟通咨询    service_session / service_message         FR-009/010/032
     九、短视频      video / video_like / video_comment
                     / video_follow                            FR-011/012/020/021/035
     十、委托销售    entrust_sale / entrust_settlement         FR-022/023/024/025
                     + 视图 v_entrust_sale_stat
     十一、AI助手    ai_chat_session / ai_chat_message
                     / ai_prompt_config / ai_content_rule      FR-026/027/028/036/037/038
     十二、钱包与结算 user_wallet / wallet_recharge
                     / wallet_transaction / entrust_receivable
                     / entrust_settle_config
     十三、通知公告  notice / notice_target / notice_read
   -----------------------------------------------------------------
   说明：不建物理外键，统一用索引 + 应用层校验，便于逻辑删除
         与 MyBatis-Plus 维护（NFR-006 / NFR-009）。
   ================================================================= */

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

/* 库与表统一使用字符集默认排序规则，避免跨表 JOIN 出现 collation 混用报错。
   MySQL 8.0 默认 utf8mb4_0900_ai_ci，5.7 默认 utf8mb4_general_ci，均为中文安全。 */
CREATE DATABASE IF NOT EXISTS `nougyou`
  DEFAULT CHARACTER SET utf8mb4;
USE `nougyou`;

/* =================================================================
   一、权限体系（RBAC）
   与后端 com.nougyou 现有实现保持一致：
   sys_dept / sys_role / sys_user / sys_permission / sys_role_permission
   ================================================================= */

DROP TABLE IF EXISTS `sys_role_permission`;
DROP TABLE IF EXISTS `sys_permission`;
DROP TABLE IF EXISTS `sys_user_role`;
DROP TABLE IF EXISTS `sys_user`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `sys_dept`;

CREATE TABLE IF NOT EXISTS `sys_dept` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `parent_id`   BIGINT       NOT NULL DEFAULT 0 COMMENT '父级ID，0为根',
    `name`        VARCHAR(64)  NOT NULL COMMENT '商户名称',
    `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '商户表';

CREATE TABLE IF NOT EXISTS `sys_role` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(64)  NOT NULL COMMENT '角色名称',
    `code`        VARCHAR(64)  NOT NULL COMMENT '角色编码',
    `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_code` (`code`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色表';

CREATE TABLE IF NOT EXISTS `sys_user` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`    VARCHAR(64)  NOT NULL COMMENT '用户名',
    `password`    VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
    `nickname`    VARCHAR(64)           DEFAULT NULL COMMENT '昵称',
    `avatar`      VARCHAR(512)          DEFAULT NULL COMMENT '头像地址',
    `mobile`      VARCHAR(20)           DEFAULT NULL COMMENT '手机号',
    `email`       VARCHAR(128)          DEFAULT NULL COMMENT '邮箱',
    `gender`      TINYINT               DEFAULT 0 COMMENT '性别：0未知 1男 2女',
    `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    `dept_id`     BIGINT                DEFAULT NULL COMMENT '商户ID',
    `role_id`     BIGINT                DEFAULT NULL COMMENT '角色ID',
    `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户表';

CREATE TABLE IF NOT EXISTS `sys_permission` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `parent_id`   BIGINT       NOT NULL DEFAULT 0 COMMENT '父级权限ID，0为根',
    `name`        VARCHAR(64)  NOT NULL COMMENT '权限名称',
    `code`        VARCHAR(100) NOT NULL COMMENT '权限标识，如 sys:user:query',
    `type`        VARCHAR(16)  NOT NULL DEFAULT 'BUTTON' COMMENT '类型：MENU 菜单 / BUTTON 操作',
    `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_permission_code` (`code`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '权限点表';

CREATE TABLE IF NOT EXISTS `sys_role_permission` (
    `role_id`       BIGINT NOT NULL COMMENT '角色ID',
    `permission_id` BIGINT NOT NULL COMMENT '权限ID',
    PRIMARY KEY (`role_id`, `permission_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色权限关联表';

/* =================================================================
   二、农户商家入驻申请（FR-013 提交 / FR-033 审核）
   ================================================================= */

DROP TABLE IF EXISTS `farmer_apply`;
CREATE TABLE IF NOT EXISTS `farmer_apply` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '申请ID',
  `apply_no`        VARCHAR(32)  NOT NULL                COMMENT '申请单号',
  `user_id`         BIGINT       NOT NULL                COMMENT '申请用户ID',
  `real_name`       VARCHAR(50)  NOT NULL                COMMENT '真实姓名',
  `id_card`         VARCHAR(20)  NOT NULL                COMMENT '身份证号',
  `phone`           VARCHAR(20)  NOT NULL                COMMENT '联系电话',
  `village`         VARCHAR(50)  NOT NULL                COMMENT '所属村',
  `poverty_card_no` VARCHAR(50)           DEFAULT NULL   COMMENT '建档立卡贫困户编号',
  `poverty_level`   VARCHAR(20)           DEFAULT NULL   COMMENT '贫困属性 一般贫困户/低保户/特困户',
  `household_num`   INT          NOT NULL DEFAULT 1      COMMENT '家庭人口数',
  `main_product`    VARCHAR(120)          DEFAULT NULL   COMMENT '拟经营品类',
  `id_card_front`   VARCHAR(255)          DEFAULT NULL   COMMENT '身份证正面照',
  `id_card_back`    VARCHAR(255)          DEFAULT NULL   COMMENT '身份证反面照',
  `poverty_proof`   VARCHAR(255)          DEFAULT NULL   COMMENT '贫困户证明附件',
  `apply_desc`      VARCHAR(500)          DEFAULT NULL   COMMENT '申请说明',
  `audit_status`    TINYINT      NOT NULL DEFAULT 0      COMMENT '审核状态 0待审核 1通过 2驳回',
  `audit_user_id`   BIGINT                DEFAULT NULL   COMMENT '审核管理员ID',
  `audit_time`      DATETIME              DEFAULT NULL   COMMENT '审核时间',
  `audit_remark`    VARCHAR(255)          DEFAULT NULL   COMMENT '审核意见',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apply_no` (`apply_no`),
  KEY `idx_user` (`user_id`),
  KEY `idx_audit_status` (`audit_status`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='贫困户入驻申请审核表';

/* =================================================================
   三、扶贫政策 / 扶贫资讯（FR-003 / FR-004 / FR-015 / FR-030）
   ================================================================= */

DROP TABLE IF EXISTS `cms_policy`;
CREATE TABLE IF NOT EXISTS `cms_policy` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '政策ID',
  `title`          VARCHAR(200) NOT NULL                COMMENT '政策标题',
  `policy_no`      VARCHAR(60)           DEFAULT NULL   COMMENT '政策文号',
  `issue_dept`     VARCHAR(100)          DEFAULT NULL   COMMENT '发布单位',
  `cover`          VARCHAR(255)          DEFAULT NULL   COMMENT '封面图',
  `summary`        VARCHAR(500)          DEFAULT NULL   COMMENT '摘要',
  `content`        LONGTEXT                              COMMENT '政策正文（富文本）',
  `publish_status` TINYINT      NOT NULL DEFAULT 1      COMMENT '状态 0草稿 1已发布 2已下架',
  `publish_time`   DATETIME              DEFAULT NULL   COMMENT '发布时间',
  `view_count`     INT          NOT NULL DEFAULT 0      COMMENT '浏览量',
  `author_id`      BIGINT                DEFAULT NULL   COMMENT '创建管理员ID',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_status_time` (`publish_status`,`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='扶贫政策表';

DROP TABLE IF EXISTS `cms_news`;
CREATE TABLE IF NOT EXISTS `cms_news` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '资讯ID',
  `title`          VARCHAR(200) NOT NULL                COMMENT '资讯标题',
  `news_type`      TINYINT      NOT NULL DEFAULT 1      COMMENT '类型 1景点宣传 2旅游推介 3乡镇历史 4地域文化 5人文地理',
  `cover`          VARCHAR(255)          DEFAULT NULL   COMMENT '封面图',
  `summary`        VARCHAR(500)          DEFAULT NULL   COMMENT '摘要',
  `content`        LONGTEXT                              COMMENT '资讯正文（富文本）',
  `location`       VARCHAR(120)          DEFAULT NULL   COMMENT '关联地点（景点/村落）',
  `publish_status` TINYINT      NOT NULL DEFAULT 1      COMMENT '状态 0草稿 1已发布 2已下架',
  `publish_time`   DATETIME              DEFAULT NULL   COMMENT '发布时间',
  `view_count`     INT          NOT NULL DEFAULT 0      COMMENT '浏览量',
  `author_id`      BIGINT                DEFAULT NULL   COMMENT '创建管理员ID',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_type_status` (`news_type`,`publish_status`),
  KEY `idx_publish_time` (`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='扶贫资讯表（景点/旅游/历史/文化/人文地理，FR-004）';

/* =================================================================
   四、扶贫项目（农家乐）：FR-005 浏览 / FR-016 申请 / FR-034 审核
   ================================================================= */

DROP TABLE IF EXISTS `farm_project`;
CREATE TABLE IF NOT EXISTS `farm_project` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '项目ID',
  `farmer_id`      BIGINT       NOT NULL                COMMENT '所属农户商家用户ID',
  `title`          VARCHAR(150) NOT NULL                COMMENT '项目名称',
  `project_type`   VARCHAR(30)  NOT NULL DEFAULT '农家乐' COMMENT '项目类型',
  `cover`          VARCHAR(255)          DEFAULT NULL   COMMENT '封面图',
  `images`         TEXT                                  COMMENT '环境图集（逗号分隔）',
  `address`        VARCHAR(200)          DEFAULT NULL   COMMENT '项目地址',
  `intro`          TEXT                                  COMMENT '项目介绍',
  `price_desc`     VARCHAR(100)          DEFAULT NULL   COMMENT '价格说明，如 人均80元',
  `capacity`       INT                   DEFAULT NULL   COMMENT '可接待人数',
  `contact_phone`  VARCHAR(20)           DEFAULT NULL   COMMENT '联系电话',
  `business_hours` VARCHAR(80)           DEFAULT NULL   COMMENT '营业时间',
  `audit_status`   TINYINT      NOT NULL DEFAULT 0      COMMENT '审核状态 0待审核 1通过 2驳回',
  `audit_user_id`  BIGINT                DEFAULT NULL   COMMENT '审核管理员ID',
  `audit_time`     DATETIME              DEFAULT NULL   COMMENT '审核时间',
  `audit_remark`   VARCHAR(255)          DEFAULT NULL   COMMENT '审核意见',
  `shelf_status`   TINYINT      NOT NULL DEFAULT 1      COMMENT '1已上架 0已下架',
  `view_count`     INT          NOT NULL DEFAULT 0      COMMENT '浏览量',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_farmer` (`farmer_id`),
  KEY `idx_audit` (`audit_status`,`shelf_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='扶贫项目（农家乐）表';

/* =================================================================
   五、农产品与购物车（FR-006 / FR-017 / FR-030）
   ================================================================= */

DROP TABLE IF EXISTS `product_category`;
CREATE TABLE IF NOT EXISTS `product_category` (
  `id`        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `name`      VARCHAR(50) NOT NULL                COMMENT '分类名称',
  `parent_id` BIGINT      NOT NULL DEFAULT 0      COMMENT '父级ID，0为一级分类',
  `icon`      VARCHAR(255)         DEFAULT NULL   COMMENT '分类图标',
  `sort`      INT         NOT NULL DEFAULT 0      COMMENT '排序',
  `status`    TINYINT     NOT NULL DEFAULT 1      COMMENT '状态 1启用 0禁用',
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农产品分类表';

DROP TABLE IF EXISTS `product`;
CREATE TABLE IF NOT EXISTS `product` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '商品ID',
  `farmer_id`      BIGINT        NOT NULL                COMMENT '所属农户商家用户ID',
  `category_id`    BIGINT        NOT NULL                COMMENT '分类ID',
  `name`           VARCHAR(150)  NOT NULL                COMMENT '商品名称',
  `cover`          VARCHAR(255)           DEFAULT NULL   COMMENT '主图',
  `images`         TEXT                                   COMMENT '图集（逗号分隔URL）',
  `price`          DECIMAL(10,2) NOT NULL                COMMENT '售价（元）',
  `original_price` DECIMAL(10,2)          DEFAULT NULL   COMMENT '原价/划线价',
  `stock`          INT           NOT NULL DEFAULT 0      COMMENT '库存',
  `unit`           VARCHAR(10)   NOT NULL DEFAULT '件'   COMMENT '计量单位',
  `weight`         DECIMAL(8,2)           DEFAULT NULL   COMMENT '单件重量（kg）',
  `origin`         VARCHAR(100)           DEFAULT NULL   COMMENT '产地',
  `is_poverty`     TINYINT       NOT NULL DEFAULT 1      COMMENT '是否扶贫助农产品 1是 0否',
  `description`    TEXT                                   COMMENT '商品详情',
  `sale_count`     INT           NOT NULL DEFAULT 0      COMMENT '累计销量',
  `shelf_status`   TINYINT       NOT NULL DEFAULT 1      COMMENT '1上架 0下架（FR-017）',
  `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_farmer` (`farmer_id`,`shelf_status`),
  KEY `idx_category` (`category_id`,`shelf_status`),
  KEY `idx_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农产品表';

DROP TABLE IF EXISTS `cart`;
CREATE TABLE IF NOT EXISTS `cart` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '购物车ID',
  `buyer_id`    BIGINT   NOT NULL                COMMENT '买家用户ID',
  `product_id`  BIGINT   NOT NULL                COMMENT '商品ID',
  `quantity`    INT      NOT NULL DEFAULT 1      COMMENT '数量',
  `selected`    TINYINT  NOT NULL DEFAULT 1      COMMENT '是否勾选 1是 0否',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_buyer_product` (`buyer_id`,`product_id`),
  KEY `idx_buyer` (`buyer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表（在线选购，FR-006）';

/* =================================================================
   六、订单（FR-007 买家管理 / FR-018 商家处理）
   ================================================================= */

DROP TABLE IF EXISTS `orders`;
CREATE TABLE IF NOT EXISTS `orders` (
  `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no`         VARCHAR(32)   NOT NULL                COMMENT '订单号',
  `buyer_id`         BIGINT        NOT NULL                COMMENT '买家用户ID',
  `farmer_id`        BIGINT        NOT NULL                COMMENT '卖家（农户商家）用户ID',
  `total_amount`     DECIMAL(10,2) NOT NULL                COMMENT '商品总额',
  `freight`          DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '运费',
  `pay_amount`       DECIMAL(10,2) NOT NULL                COMMENT '应付/实付金额',
  `pay_status`       TINYINT       NOT NULL DEFAULT 0      COMMENT '支付状态 0未支付 1已支付 2已退款',
  `pay_type`         TINYINT                DEFAULT NULL   COMMENT '支付方式 1模拟支付(已下线) 2微信 3支付宝 4钱包余额',
  `pay_time`         DATETIME               DEFAULT NULL   COMMENT '支付时间',
  `trade_no`         VARCHAR(64)            DEFAULT NULL   COMMENT '支付宝交易号，模拟支付为空',
  `order_status`     TINYINT       NOT NULL DEFAULT 0      COMMENT '0待付款 1待发货 2待收货 3已完成 4已取消 5售后中',
  `receiver_name`    VARCHAR(50)   NOT NULL                COMMENT '收货人',
  `receiver_phone`   VARCHAR(20)   NOT NULL                COMMENT '收货电话',
  `receiver_address` VARCHAR(255)  NOT NULL                COMMENT '收货地址',
  `remark`           VARCHAR(255)           DEFAULT NULL   COMMENT '买家备注',
  `logistics_company` VARCHAR(50)           DEFAULT NULL   COMMENT '物流公司',
  `logistics_no`     VARCHAR(60)            DEFAULT NULL   COMMENT '物流单号',
  `ship_time`        DATETIME               DEFAULT NULL   COMMENT '发货时间',
  `finish_time`      DATETIME               DEFAULT NULL   COMMENT '完成时间',
  `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`          TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_buyer` (`buyer_id`,`order_status`),
  KEY `idx_farmer` (`farmer_id`,`order_status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单主表（按买家-商家维度拆单）';

DROP TABLE IF EXISTS `order_item`;
CREATE TABLE IF NOT EXISTS `order_item` (
  `id`            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '明细ID',
  `order_id`      BIGINT        NOT NULL                COMMENT '订单ID',
  `product_id`    BIGINT        NOT NULL                COMMENT '商品ID',
  `entrust_id`    BIGINT                 DEFAULT NULL   COMMENT '委托销售关系ID（为空表示商家自营，FR-024/025）',
  `product_name`  VARCHAR(150)  NOT NULL                COMMENT '下单时商品名快照',
  `product_cover` VARCHAR(255)           DEFAULT NULL   COMMENT '下单时主图快照',
  `price`         DECIMAL(10,2) NOT NULL                COMMENT '下单单价',
  `quantity`      INT           NOT NULL                COMMENT '购买数量',
  `subtotal`      DECIMAL(10,2) NOT NULL                COMMENT '小计金额',
  PRIMARY KEY (`id`),
  KEY `idx_order` (`order_id`),
  KEY `idx_product` (`product_id`),
  KEY `idx_entrust` (`entrust_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细表';

/* =================================================================
   七、售后服务（FR-008 提交查询 / FR-019 处理）
   ================================================================= */

DROP TABLE IF EXISTS `after_sale`;
CREATE TABLE IF NOT EXISTS `after_sale` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '售后ID',
  `after_sale_no`  VARCHAR(32)   NOT NULL                COMMENT '售后单号',
  `order_id`       BIGINT        NOT NULL                COMMENT '订单ID',
  `order_item_id`  BIGINT                 DEFAULT NULL   COMMENT '订单明细ID',
  `buyer_id`       BIGINT        NOT NULL                COMMENT '买家ID',
  `farmer_id`      BIGINT        NOT NULL                COMMENT '商家ID',
  `sale_type`      TINYINT       NOT NULL DEFAULT 1      COMMENT '类型 1仅退款 2退货退款 3换货 4咨询',
  `reason`         VARCHAR(100)           DEFAULT NULL   COMMENT '售后原因',
  `description`    VARCHAR(500)           DEFAULT NULL   COMMENT '问题描述',
  `images`         TEXT                                   COMMENT '凭证图片（逗号分隔）',
  `refund_amount`  DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '退款金额',
  `status`         TINYINT       NOT NULL DEFAULT 0      COMMENT '状态 0待处理 1处理中 2已完成 3已驳回',
  `handle_user_id` BIGINT                 DEFAULT NULL   COMMENT '处理人ID',
  `handle_time`    DATETIME               DEFAULT NULL   COMMENT '处理时间',
  `handle_remark`  VARCHAR(255)           DEFAULT NULL   COMMENT '处理意见',
  `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_after_sale_no` (`after_sale_no`),
  KEY `idx_buyer` (`buyer_id`,`status`),
  KEY `idx_farmer` (`farmer_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='售后诉求表';

/* =================================================================
   八、沟通咨询（FR-009 平台客服 / FR-010 联系商家 / FR-032 管理员客服）
   用 target_type 一套表兼容「平台客服」与「直接联系商家」两种方案
   ================================================================= */

DROP TABLE IF EXISTS `service_session`;
CREATE TABLE IF NOT EXISTS `service_session` (
  `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '会话ID',
  `session_no`    VARCHAR(32) NOT NULL                COMMENT '会话编号',
  `user_id`       BIGINT      NOT NULL                COMMENT '发起方用户ID',
  `user_role`     VARCHAR(20) NOT NULL                COMMENT '发起方角色 BUYER/FARMER',
  `target_type`   TINYINT     NOT NULL DEFAULT 1      COMMENT '1平台客服（FR-009） 2农户商家（FR-010）',
  `target_id`     BIGINT               DEFAULT NULL   COMMENT '目标用户ID（联系商家时为商家ID）',
  `product_id`    BIGINT               DEFAULT NULL   COMMENT '咨询商品ID（从商品页发起时记录，FR-010）',
  `admin_id`      BIGINT               DEFAULT NULL   COMMENT '接待管理员ID（FR-032）',
  `status`        TINYINT     NOT NULL DEFAULT 0      COMMENT '0排队中 1进行中 2已结束',
  `last_msg_time` DATETIME             DEFAULT NULL   COMMENT '最后消息时间',
  `start_time`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `end_time`      DATETIME             DEFAULT NULL   COMMENT '结束时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_no` (`session_no`),
  KEY `idx_user` (`user_id`,`status`),
  KEY `idx_target` (`target_type`,`target_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客服/沟通会话表';

DROP TABLE IF EXISTS `service_message`;
CREATE TABLE IF NOT EXISTS `service_message` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `session_id`   BIGINT      NOT NULL                COMMENT '会话ID',
  `sender_id`    BIGINT      NOT NULL                COMMENT '发送人ID',
  `sender_role`  VARCHAR(20) NOT NULL                COMMENT '发送人角色 BUYER/FARMER/ADMIN',
  `content_type` TINYINT     NOT NULL DEFAULT 1      COMMENT '内容类型 1文本 2图片',
  `content`      TEXT        NOT NULL                COMMENT '消息内容',
  `is_read`      TINYINT     NOT NULL DEFAULT 0      COMMENT '0未读 1已读',
  `create_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session` (`session_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话消息表';

/* =================================================================
   九、短视频（FR-011 观看 / FR-012 互动 / FR-020 发布 / FR-021、FR-035 审核）
   ================================================================= */

DROP TABLE IF EXISTS `video`;
CREATE TABLE IF NOT EXISTS `video` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '视频ID',
  `farmer_id`     BIGINT       NOT NULL                COMMENT '发布农户商家ID',
  `title`         VARCHAR(150) NOT NULL                COMMENT '视频标题',
  `cover`         VARCHAR(255)          DEFAULT NULL   COMMENT '封面图',
  `video_url`     VARCHAR(255) NOT NULL                COMMENT '视频地址',
  `duration`      INT          NOT NULL DEFAULT 0      COMMENT '时长（秒）',
  `description`   VARCHAR(500)          DEFAULT NULL   COMMENT '简介',
  `audit_status`  TINYINT      NOT NULL DEFAULT 0      COMMENT '审核状态 0待审核 1通过 2驳回（FR-021/035）',
  `audit_user_id` BIGINT                DEFAULT NULL   COMMENT '审核管理员ID',
  `audit_time`    DATETIME              DEFAULT NULL   COMMENT '审核时间',
  `audit_remark`  VARCHAR(255)          DEFAULT NULL   COMMENT '审核意见',
  `like_count`    INT          NOT NULL DEFAULT 0      COMMENT '点赞数',
  `comment_count` INT          NOT NULL DEFAULT 0      COMMENT '评论数',
  `view_count`    INT          NOT NULL DEFAULT 0      COMMENT '播放量',
  `publish_time`  DATETIME              DEFAULT NULL   COMMENT '审核通过后的展示时间',
  `status`        TINYINT      NOT NULL DEFAULT 1      COMMENT '1正常 0已下架',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_farmer` (`farmer_id`),
  KEY `idx_audit` (`audit_status`),
  KEY `idx_publish` (`status`,`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短视频表';

DROP TABLE IF EXISTS `video_like`;
CREATE TABLE IF NOT EXISTS `video_like` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT,
  `video_id`    BIGINT   NOT NULL COMMENT '视频ID',
  `user_id`     BIGINT   NOT NULL COMMENT '点赞用户ID',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_video_user` (`video_id`,`user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短视频点赞表';

DROP TABLE IF EXISTS `video_comment`;
CREATE TABLE IF NOT EXISTS `video_comment` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `video_id`    BIGINT       NOT NULL                COMMENT '视频ID',
  `user_id`     BIGINT       NOT NULL                COMMENT '评论用户ID',
  `parent_id`   BIGINT       NOT NULL DEFAULT 0      COMMENT '父评论ID，0为一级评论',
  `content`     VARCHAR(500) NOT NULL                COMMENT '评论内容',
  `like_count`  INT          NOT NULL DEFAULT 0      COMMENT '评论点赞数',
  `status`      TINYINT      NOT NULL DEFAULT 1      COMMENT '1正常 0已删除',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_video` (`video_id`,`status`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短视频评论表';

DROP TABLE IF EXISTS `video_follow`;
CREATE TABLE IF NOT EXISTS `video_follow` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT   NOT NULL COMMENT '关注人（买家）用户ID',
  `farmer_id`   BIGINT   NOT NULL COMMENT '被关注农户商家ID',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_farmer` (`user_id`,`farmer_id`),
  KEY `idx_farmer` (`farmer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='关注农户商家表（FR-012）';

/* =================================================================
   十、委托销售（FR-022 关系建立 / FR-023 分成 / FR-024、FR-025 数据双向）
   ================================================================= */

DROP TABLE IF EXISTS `entrust_sale`;
CREATE TABLE IF NOT EXISTS `entrust_sale` (
  `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '委托关系ID',
  `entrust_no`      VARCHAR(32)  NOT NULL                COMMENT '委托编号',
  `entrust_user_id` BIGINT       NOT NULL                COMMENT '委托方用户ID（不便自主经营的农户）',
  `agent_user_id`   BIGINT       NOT NULL                COMMENT '受托方用户ID（代销农户商家）',
  `product_id`      BIGINT       NOT NULL                COMMENT '被委托商品ID',
  `split_ratio`     DECIMAL(5,2) NOT NULL DEFAULT 20.00  COMMENT '受托方分成比例（%），FR-023',
  `settle_cycle`    TINYINT      NOT NULL DEFAULT 1      COMMENT '结算周期 1按月 2按季 3按单',
  `agreement_desc`  VARCHAR(500)          DEFAULT NULL   COMMENT '分成方案约定说明',
  `start_date`      DATE                  DEFAULT NULL   COMMENT '生效开始日',
  `end_date`        DATE                  DEFAULT NULL   COMMENT '生效结束日',
  `status`          TINYINT      NOT NULL DEFAULT 0      COMMENT '0待受托方确认 1生效中 2已终止',
  `confirm_time`    DATETIME              DEFAULT NULL   COMMENT '受托方确认时间',
  `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_entrust_no` (`entrust_no`),
  KEY `idx_entrust_user` (`entrust_user_id`,`status`),
  KEY `idx_agent_user` (`agent_user_id`,`status`),
  KEY `idx_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='委托销售关系表（FR-022）';

DROP TABLE IF EXISTS `entrust_settlement`;
CREATE TABLE IF NOT EXISTS `entrust_settlement` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '结算ID',
  `entrust_id`     BIGINT        NOT NULL                COMMENT '委托关系ID',
  `settle_month`   VARCHAR(7)    NOT NULL                COMMENT '结算月份 yyyy-MM',
  `settle_type`    TINYINT       NOT NULL DEFAULT 1      COMMENT '1周期结算 2提前结算',
  `settle_seq`     INT           NOT NULL DEFAULT 1      COMMENT '同月同类型序号',
  `sale_qty`       INT           NOT NULL DEFAULT 0      COMMENT '销量',
  `sale_amount`    DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '销售额',
  `refund_qty`     INT           NOT NULL DEFAULT 0      COMMENT '退单数量',
  `refund_amount`  DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '退款金额',
  `entrust_income` DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '委托方应得',
  `agent_income`   DECIMAL(10,2) NOT NULL DEFAULT 0      COMMENT '受托方应得',
  `status`         TINYINT       NOT NULL DEFAULT 0      COMMENT '0待结算 1已结算',
  `pay_status`     TINYINT       NOT NULL DEFAULT 1      COMMENT '0待入账 1已入钱包',
  `pay_time`       DATETIME               DEFAULT NULL   COMMENT '钱包入账时间',
  `settle_time`    DATETIME               DEFAULT NULL   COMMENT '结算时间',
  `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_entrust_period` (`entrust_id`,`settle_month`,`settle_type`,`settle_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='委托销售结算表（FR-024/025）';

/* 委托代销应收明细：每笔确认收货的订单明细挂一条，结算按行核销 */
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

/* =================================================================
   十一、AI 助手（FR-026 咨询 / FR-027、028 统计与分析 / FR-036~038 管理）
   ================================================================= */

DROP TABLE IF EXISTS `ai_chat_session`;
CREATE TABLE IF NOT EXISTS `ai_chat_session` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '会话ID',
  `user_id`     BIGINT       NOT NULL                COMMENT '提问用户ID',
  `scene_code`  VARCHAR(30)  NOT NULL DEFAULT 'BIZ_CONSULT' COMMENT '场景 BIZ_CONSULT咨询/SALE_STAT统计/SALE_ANALYSIS可行性分析',
  `title`       VARCHAR(150)          DEFAULT NULL   COMMENT '会话标题（首问摘要）',
  `model`       VARCHAR(50)           DEFAULT NULL   COMMENT '模型标识',
  `msg_count`   INT          NOT NULL DEFAULT 0      COMMENT '消息条数',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`,`create_time`),
  KEY `idx_scene` (`scene_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI对话会话表';

DROP TABLE IF EXISTS `ai_chat_message`;
CREATE TABLE IF NOT EXISTS `ai_chat_message` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `session_id`  BIGINT       NOT NULL                COMMENT '会话ID',
  `msg_role`    VARCHAR(20)  NOT NULL                COMMENT '角色 user/assistant/system',
  `content`     LONGTEXT     NOT NULL                COMMENT '消息内容（FR-036 后台可监控）',
  `token_count` INT          NOT NULL DEFAULT 0      COMMENT 'token 消耗',
  `is_flagged`  TINYINT      NOT NULL DEFAULT 0      COMMENT '是否命中管控规则 1是（FR-038）',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session` (`session_id`,`create_time`),
  KEY `idx_flagged` (`is_flagged`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI对话消息表';

DROP TABLE IF EXISTS `ai_prompt_config`;
CREATE TABLE IF NOT EXISTS `ai_prompt_config` (
  `id`             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `scene_code`     VARCHAR(30) NOT NULL                COMMENT '场景编码',
  `scene_name`     VARCHAR(50) NOT NULL                COMMENT '场景名称',
  `prompt_content` TEXT        NOT NULL                COMMENT '提示词内容（FR-037）',
  `version`        INT         NOT NULL DEFAULT 1      COMMENT '版本号',
  `is_enable`      TINYINT     NOT NULL DEFAULT 1      COMMENT '1启用 0停用',
  `update_user_id` BIGINT               DEFAULT NULL   COMMENT '最后修改管理员ID',
  `create_time`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scene_version` (`scene_code`,`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI提示词配置表（版本化，支持回滚）';

DROP TABLE IF EXISTS `ai_content_rule`;
CREATE TABLE IF NOT EXISTS `ai_content_rule` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '规则ID',
  `rule_name`   VARCHAR(80)  NOT NULL                COMMENT '规则名称（FR-038）',
  `rule_type`   TINYINT      NOT NULL DEFAULT 1      COMMENT '1敏感词 2业务边界 3输出格式约束',
  `keywords`    VARCHAR(500)          DEFAULT NULL   COMMENT '关键词/正则，逗号分隔',
  `action`      TINYINT      NOT NULL DEFAULT 1      COMMENT '命中动作 1拦截 2改写 3提示',
  `remark`      VARCHAR(255)          DEFAULT NULL   COMMENT '备注',
  `is_enable`   TINYINT      NOT NULL DEFAULT 1      COMMENT '1启用 0停用',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI内容管控规则表';

/* =================================================================
   十二、委托销售统计视图（FR-024 / FR-025 委托双方数据双向可见）
   委托方与受托方查询同一视图，即可看到销量、销售额、退单、库存、分成
   ================================================================= */

DROP VIEW IF EXISTS `v_entrust_sale_stat`;
CREATE VIEW `v_entrust_sale_stat` AS
SELECT
  e.id                                   AS entrust_id,
  e.entrust_no                           AS entrust_no,
  e.entrust_user_id                      AS entrust_user_id,
  eu.nickname                            AS entrust_user_name,
  e.agent_user_id                        AS agent_user_id,
  au.nickname                            AS agent_user_name,
  e.product_id                           AS product_id,
  p.name                                 AS product_name,
  p.stock                                AS stock,
  p.sale_count                           AS total_sale_count,
  e.split_ratio                          AS split_ratio,
  e.status                               AS entrust_status,
  IFNULL(s.sale_qty, 0)                  AS sale_qty,
  IFNULL(s.sale_amount, 0)               AS sale_amount,
  IFNULL(t.transit_qty, 0)               AS transit_qty,
  IFNULL(t.transit_amount, 0)            AS transit_amount,
  IFNULL(r.refund_qty, 0)                AS refund_qty,
  IFNULL(r.refund_amount, 0)             AS refund_amount,
  ROUND((IFNULL(s.sale_amount, 0) - IFNULL(r.refund_amount, 0)) * (100 - e.split_ratio) / 100, 2) AS entrust_income,
  ROUND((IFNULL(s.sale_amount, 0) - IFNULL(r.refund_amount, 0)) * e.split_ratio / 100, 2)         AS agent_income
FROM `entrust_sale` e
JOIN `product` p         ON p.id = e.product_id
LEFT JOIN `sys_user` eu  ON eu.id = e.entrust_user_id
LEFT JOIN `sys_user` au  ON au.id = e.agent_user_id
/* 已完成：计入销售额与分成 */
LEFT JOIN (
  SELECT oi.entrust_id,
         SUM(oi.quantity) AS sale_qty,
         SUM(oi.subtotal) AS sale_amount
  FROM `order_item` oi
  JOIN `orders` o ON o.id = oi.order_id AND o.pay_status = 1 AND o.order_status = 3
  WHERE oi.entrust_id IS NOT NULL
  GROUP BY oi.entrust_id
) s ON s.entrust_id = e.id
/* 在途：已支付但未完成，只展示不计入分成 */
LEFT JOIN (
  SELECT oi.entrust_id,
         SUM(oi.quantity) AS transit_qty,
         SUM(oi.subtotal) AS transit_amount
  FROM `order_item` oi
  JOIN `orders` o ON o.id = oi.order_id AND o.pay_status = 1 AND o.order_status IN (1, 2, 5)
  WHERE oi.entrust_id IS NOT NULL
  GROUP BY oi.entrust_id
) t ON t.entrust_id = e.id
/* 退款：只减已完成订单的已完结售后 */
LEFT JOIN (
  SELECT oi.entrust_id,
         SUM(oi.quantity)     AS refund_qty,
         SUM(a.refund_amount) AS refund_amount
  FROM `after_sale` a
  JOIN `order_item` oi ON oi.id = a.order_item_id
  JOIN `orders` o      ON o.id = oi.order_id AND o.order_status = 3
  WHERE a.status = 2 AND oi.entrust_id IS NOT NULL
  GROUP BY oi.entrust_id
) r ON r.entrust_id = e.id;

SET FOREIGN_KEY_CHECKS = 1;


/* ################################################################
   #                                                              #
   #                    初 始 化 模 拟 数 据                        #
   #                                                              #
   ################################################################ */

USE `nougyou`;

/* 与后端 com.nougyou.config.DataInitializer 一致：id 1 管理员 / 2 买家 / 3 农户商家 */

/* 商户复用 sys_dept，与后端「用户管理-商户」树一致 */

/* 所有账号密码均为 123456，存 BCrypt 密文；若登录校验不通过请用
   new BCryptPasswordEncoder().encode("123456") 重新生成后替换 */

/* 与后端 com.nougyou.config.DataInitializer 保持一致：
   4 个菜单权限 + 19 个接口/按钮权限，共 23 个权限点。
   type：MENU 菜单 / BUTTON 操作 */

/* 角色授权：与后端默认配置一致（FR-039） */













/* 演示素材：视频与封面放在 backend/src/main/resources/static/media 下，由 http://localhost:9000/nougyou/seed/media/** 直接播放；
   商家在门户上传的真实视频走 MinIO（不可用时落本地 uploads 目录）。 */




/* 蔡建华(6) 识字不多、不便操作线上设备，委托吴国平(4)、郑秀兰(5) 代销地瓜干 */

/* 说明：结算表为按月的汇集结果，订单表中仅保留了部分抽样订单，故金额不逐一对应 */















/* 管理员：全部 13 个权限点 */

/* 农户商家：观看互动 + 发布 / 我的视频 / 删除 */

/* 买家：观看与互动，不能发布 */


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





/* -----------------------------------------------------------------
   27. 委托结算定时任务设置（单行配置，接口文档 API-095 要求可定时）
   ----------------------------------------------------------------- */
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


/* =================================================================
   初始化完成
   -----------------------------------------------------------------
   数据规模：角色 3 / 用户 10 / 权限 37 / 入驻申请 5 / 政策 6
             资讯 6 / 农家乐 5 / 商品 10 / 订单 9 / 售后 4
             客服会话 4+8 / 短视频 6 / 委托关系 3 / AI 会话 4+12
             合计 245 行模拟数据
   登录账号：buyer01~04、farmer01~03、admin01~02，密码均为 123456
   ================================================================= */

-- ============================================================
-- 公告模块（notice / notice_target / notice_read）
-- 原 doc/notice_module.sql，已并入本文件，独立脚本可删除
-- ============================================================

CREATE TABLE IF NOT EXISTS `notice` (
  `id`             bigint       NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `title`          varchar(200) NOT NULL COMMENT '通知标题',
  `content`        longtext              COMMENT '通知内容（富文本 HTML）',
  `type`           tinyint      NOT NULL DEFAULT '1' COMMENT '类型：1通知 2公告 3提醒',
  `level`          varchar(8)   NOT NULL DEFAULT 'L' COMMENT '等级：L普通 M重要 H紧急',
  `target_type`    tinyint      NOT NULL DEFAULT '1' COMMENT '目标：1全体用户 2指定用户',
  `publish_status` tinyint      NOT NULL DEFAULT '0' COMMENT '状态：0未发布 1已发布 -1已撤回',
  `publisher_id`   bigint                DEFAULT NULL COMMENT '发布人（管理员）ID',
  `publish_time`   datetime              DEFAULT NULL COMMENT '发布时间',
  `revoke_time`    datetime              DEFAULT NULL COMMENT '撤回时间',
  `create_time`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`        tinyint      NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1删除',
  PRIMARY KEY (`id`),
  KEY `idx_status_time` (`publish_status`, `publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知公告';

CREATE TABLE IF NOT EXISTS `notice_target` (
  `id`         bigint NOT NULL AUTO_INCREMENT,
  `notice_id`  bigint NOT NULL COMMENT '通知ID',
  `user_id`    bigint NOT NULL COMMENT '接收用户ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_user` (`notice_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知指定接收人（target_type=2 时生效）';

CREATE TABLE IF NOT EXISTS `notice_read` (
  `id`        bigint   NOT NULL AUTO_INCREMENT,
  `notice_id` bigint   NOT NULL COMMENT '通知ID',
  `user_id`   bigint   NOT NULL COMMENT '用户ID',
  `read_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '阅读时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_notice_user` (`notice_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知已读记录（无记录=未读）';
