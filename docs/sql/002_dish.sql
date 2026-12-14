-- ============================================================
-- 表 2/7：dish（单品菜）                依赖：无
-- 执行：docker exec -i onetable-mysql mysql -uonetable -p<密码> one_table < docs/sql/002_dish.sql
--
-- 公共列 4 列：id / create_time / update_time / version，必须紧跟 id 之后、业务列之前（不放列尾）；说明见 001_wx_user.sql 文件头。
-- 本文件末尾附带 5 条演示种子数据，可整段删除，不影响表结构。
-- ============================================================

CREATE TABLE IF NOT EXISTS `dish` (
    `id`          BIGINT        NOT NULL                    COMMENT '主键',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version`     INT           NOT NULL DEFAULT 1          COMMENT '乐观锁版本号',
    `name`        VARCHAR(64)   NOT NULL                    COMMENT '菜品名称',
    `category`    VARCHAR(32)   NOT NULL                    COMMENT '分类：凉菜 / 热菜 / 汤 / 主食',
    `price`       DECIMAL(10,2) NOT NULL                    COMMENT '单价（元）',
    `cover_url`   VARCHAR(512)  DEFAULT NULL                COMMENT '封面图 URL，存 MinIO 返回的地址',
    `description` VARCHAR(512)  DEFAULT NULL                COMMENT '简介',
    `status`      TINYINT       NOT NULL DEFAULT 1          COMMENT '1 上架 / 0 下架',
    `sort`        INT           NOT NULL DEFAULT 0          COMMENT '排序值，越小越靠前',
    PRIMARY KEY (`id`),
    KEY `idx_category_status` (`category`, `status`) COMMENT '列表页：按分类筛上架菜品'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '单品菜';

-- ------------------------------------------------------------
-- 演示种子数据（幂等：先删固定 id 再插；id 用小整数，与 Java 侧雪花生成的 19 位不会撞）
-- 不写 create_time / update_time / version，故意让 DDL 的 DEFAULT 生效，用于验证双保险
-- ------------------------------------------------------------

INSERT INTO `dish` (`id`, `name`, `category`, `price`, `description`, `status`, `sort`) VALUES
    (1, '鸿运乳猪',   '热菜', 888.00, '整只脆皮乳猪，喜宴头道硬菜', 1, 10),
    (2, '白灼基围虾', '热菜', 128.00, '当天直采活虾，白灼保留原味', 1, 20),
    (3, '清蒸鲈鱼',   '热菜', 168.00, '现杀鲈鱼，豉油清蒸',         1, 30),
    (4, '凉拌三丝',   '凉菜',  38.00, '海蜇、萝卜、黄瓜三丝拌制',   1, 40),
    (5, '老火例汤',   '汤',    36.00, '演示用：已下架，列表页应过滤掉', 0, 50);

-- 验证：version=1、deleted 列不存在、两个时间字段都非 NULL 即说明 DDL DEFAULT 生效
SELECT `id`, `name`, `category`, `price`, `status`, `create_time`, `update_time`, `version`
FROM `dish` ORDER BY `sort`;
