-- ============================================================
-- 表 4/7：set_menu_item（套餐含哪些菜，多对多中间表）
-- 依赖：dish(002)、set_menu(003) —— 仅逻辑引用，数据库层刻意不加外键
-- 执行：docker exec -i onetable-mysql mysql -uonetable -p<密码> one_table < docs/sql/004_set_menu_item.sql
--
-- 公共列 4 列：id / create_time / update_time / version，必须紧跟 id 之后、业务列之前（不放列尾）；说明见 001_wx_user.sql 文件头。
-- ⚠️ 本表只回答「这一桌有什么菜」，绝不参与计价，禁止加 price 列。
-- ⚠️ quantity = 这道菜在「一桌」里几份，不是用户买了几份、也不是下单桌数。
-- 改套餐内容 = 物理删掉该 set_menu_id 全部行 + 批量插；因此下单必须把内容拷进
-- order_item.item_snapshot，否则历史订单会跟着后台改菜单而变。
-- ============================================================

CREATE TABLE IF NOT EXISTS `set_menu_item` (
    `id`          BIGINT      NOT NULL                    COMMENT '主键',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version`     INT         NOT NULL DEFAULT 1          COMMENT '乐观锁版本号',
    `set_menu_id` BIGINT      NOT NULL                    COMMENT '套餐 ID，指向 set_menu.id（无外键）',
    `dish_id`     BIGINT      NOT NULL                    COMMENT '菜品 ID，指向 dish.id（无外键）',
    `quantity`    INT         NOT NULL DEFAULT 1          COMMENT '这道菜在一桌套餐里几份（每桌份数）',
    `sort`        INT         NOT NULL DEFAULT 0          COMMENT '套餐内展示顺序',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_set_menu_dish` (`set_menu_id`, `dish_id`) COMMENT '防同一道菜在同一套餐里重复添加；同时是按 set_menu_id 查内容的最左前缀索引',
    KEY `idx_dish` (`dish_id`) COMMENT '反查这道菜被哪些套餐用了，下架前提示影响范围'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '套餐含哪些菜';
