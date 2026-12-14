-- ============================================================
-- 表 5/7：banquet_order（订单主表）
-- 依赖：wx_user(001) —— 仅逻辑引用，不加外键
-- 执行：docker exec -i onetable-mysql mysql -uonetable -p<密码> one_table < docs/sql/005_banquet_order.sql
--
-- 公共列 4 列：id / create_time / update_time / version，必须紧跟 id 之后、业务列之前（不放列尾）；说明见 001_wx_user.sql 文件头。
-- 表名避开 MySQL 保留字 order。桌数 / 联系人 / 地址 / 上门时间都是整单一份，
-- 且天然是快照语义：用户以后改 wx_user.phone 不影响历史订单。
-- ⚠️ total_amount 唯一来源 = SUM(order_item.subtotal_amount)；
--    改 table_count 必须同步重算所有明细行 quantity / subtotal_amount 和订单头金额（version 防并发）。
-- ============================================================

CREATE TABLE IF NOT EXISTS `banquet_order` (
    `id`              BIGINT        NOT NULL                    COMMENT '主键',
    `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version`         INT           NOT NULL DEFAULT 1          COMMENT '乐观锁版本号',
    `order_no`        VARCHAR(32)   NOT NULL                    COMMENT '业务单号',
    `user_id`         BIGINT        NOT NULL                    COMMENT '下单用户，指向 wx_user.id（无外键）',
    `table_count`     INT           NOT NULL                    COMMENT '桌数',
    `total_amount`    DECIMAL(10,2) NOT NULL                    COMMENT '商品合计',
    `discount_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00       COMMENT '优惠金额',
    `pay_amount`      DECIMAL(10,2) NOT NULL                    COMMENT '应付金额',
    `status`          TINYINT       NOT NULL                    COMMENT '状态机：0 已取消 / 10 待确认 / 20 已确认 / 30 服务中 / 40 已完成',
    `pay_status`      TINYINT       NOT NULL DEFAULT 0          COMMENT '0 未支付 / 1 已支付 / 2 已退款',
    `contact_name`    VARCHAR(32)   NOT NULL                    COMMENT '联系人姓名',
    `contact_phone`   VARCHAR(20)   NOT NULL                    COMMENT '手填联系电话，默认带出 wx_user.phone 但允许改；订单快照',
    `service_time`    DATETIME      NOT NULL                    COMMENT '上门制作时间',
    `service_period`  TINYINT       NOT NULL DEFAULT 1          COMMENT '1 午宴 / 2 晚宴',
    `province`        VARCHAR(32)   DEFAULT NULL                COMMENT '省',
    `city`            VARCHAR(32)   DEFAULT NULL                COMMENT '市',
    `district`        VARCHAR(32)   DEFAULT NULL                COMMENT '区/县',
    `address_detail`  VARCHAR(255)  NOT NULL                    COMMENT '详细地址',
    `longitude`       DECIMAL(10,6) DEFAULT NULL                COMMENT '经度，便于以后派单/导航',
    `latitude`        DECIMAL(10,6) DEFAULT NULL                COMMENT '纬度',
    `remark`          VARCHAR(512)  DEFAULT NULL                COMMENT '用户备注',
    `confirm_time`    DATETIME      DEFAULT NULL                COMMENT '商家确认时间',
    `cancel_time`     DATETIME      DEFAULT NULL                COMMENT '取消时间',
    `finish_time`     DATETIME      DEFAULT NULL                COMMENT '完成时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_user_status` (`user_id`, `status`) COMMENT '我的订单列表',
    KEY `idx_service_time` (`service_time`) COMMENT '后台按日期排期'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '酒席订单主表';
