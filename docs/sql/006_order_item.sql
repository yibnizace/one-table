-- ============================================================
-- 表 6/7：order_item（订单明细：计价行 + 全量快照）
-- 依赖：banquet_order(005)；item_id 多态指向 dish(002) / set_menu(003)，无外键
-- 执行：docker exec -i onetable-mysql mysql -uonetable -p<密码> one_table < docs/sql/006_order_item.sql
--
-- 公共列 4 列：id / create_time / update_time / version，必须紧跟 id 之后、业务列之前（不放列尾）；说明见 001_wx_user.sql 文件头。
-- ⚠️ 每行都是计价行，SUM(subtotal_amount) 直接等于订单头金额，不需要过滤父子行。
-- ⚠️ 套餐里的菜「不展开」成明细行：套餐就是一行，含哪些菜记在 item_snapshot JSON。
--    否则整桌打包价摊到每道菜上除不尽、后台改套餐还会篡改历史订单。
-- ⚠️ item_snapshot 在 DDL 层只能写 NULL（MySQL 无法按 item_type 做条件非空约束）：
--    「item_type=2 套餐行必填、item_type=1 单品行为 NULL」由应用层在下单时保证。
-- ============================================================

CREATE TABLE IF NOT EXISTS `order_item` (
    `id`                 BIGINT        NOT NULL                    COMMENT '主键',
    `create_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version`            INT           NOT NULL DEFAULT 1          COMMENT '乐观锁版本号',
    `order_id`           BIGINT        NOT NULL                    COMMENT '订单 ID，指向 banquet_order.id（无外键）',
    `item_type`          TINYINT       NOT NULL                    COMMENT '1 单品菜 → dish.id；2 套餐 → set_menu.id。只有这两种，不存「套餐内的菜」',
    `item_id`            BIGINT        NOT NULL                    COMMENT '多态指向，无外键；允许指向已被删除的商品',
    `item_name`          VARCHAR(128)  NOT NULL                    COMMENT '快照：下单时的名称',
    `item_cover_url`     VARCHAR(512)  DEFAULT NULL                COMMENT '快照：下单时的封面图',
    `unit_price`         DECIMAL(10,2) NOT NULL                    COMMENT '快照：单品行取 dish.price，套餐行取 set_menu.price（每桌价）',
    `quantity_per_table` INT           NOT NULL DEFAULT 1          COMMENT '每桌几份',
    `quantity`           INT           NOT NULL                    COMMENT '最终份数 = quantity_per_table × banquet_order.table_count',
    `subtotal_amount`    DECIMAL(10,2) NOT NULL                    COMMENT '= unit_price × quantity，冗余便于对账',
    `item_snapshot`      TEXT          DEFAULT NULL                COMMENT '套餐行必填（应用层保证）：当时含哪些菜的 JSON 数组，如 [{"dish_id":1001,"name":"鸿运乳猪","qty_per_table":1}]；单品行为 NULL',
    PRIMARY KEY (`id`),
    KEY `idx_order_id` (`order_id`) COMMENT '查一单的明细'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单明细（计价行+快照）';
