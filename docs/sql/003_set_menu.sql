-- ============================================================
-- 表 3/7：set_menu（酒席套餐，按桌计价）    依赖：无（set_menu_item 在 004）
-- 执行：docker exec -i onetable-mysql mysql -uonetable -p<密码> one_table < docs/sql/003_set_menu.sql
--
-- 公共列 4 列：id / create_time / update_time / version，必须紧跟 id 之后、业务列之前（不放列尾）；说明见 001_wx_user.sql 文件头。
-- price 是「每桌打包价」，不是整单价，也不等于内含菜单价之和。
-- ============================================================

CREATE TABLE IF NOT EXISTS `set_menu` (
    `id`               BIGINT        NOT NULL                    COMMENT '主键',
    `create_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version`          INT           NOT NULL DEFAULT 1          COMMENT '乐观锁版本号',
    `name`             VARCHAR(64)   NOT NULL                    COMMENT '套餐名',
    `price`            DECIMAL(10,2) NOT NULL                    COMMENT '套餐价',
    `dish_count`       INT           DEFAULT NULL                COMMENT '含几道菜',
    `type`             VARCHAR(32)   DEFAULT NULL                COMMENT '喜宴 / 寿宴 / 满月 / 商务',
    `cover_url`        VARCHAR(512)  DEFAULT NULL                COMMENT '封面图 URL',
    `description`      VARCHAR(512)  DEFAULT NULL                COMMENT '简介',
    `status`           TINYINT       NOT NULL DEFAULT 1          COMMENT '1 上架 / 0 下架',
    `sort`             INT           NOT NULL DEFAULT 0          COMMENT '排序值，越小越靠前',
    PRIMARY KEY (`id`),
    KEY `idx_status_sort` (`status`, `sort`) COMMENT '列表页：筛上架套餐并按 sort 排'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '酒席套餐';
