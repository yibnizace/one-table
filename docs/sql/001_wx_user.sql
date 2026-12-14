-- ============================================================
-- 表 1/7：wx_user（微信用户账号）        依赖：无
-- 执行：docker exec -i onetable-mysql mysql -uonetable -p<密码> one_table < docs/sql/001_wx_user.sql
--
-- 公共列 4 列来自 common/entity/BaseEntity.java，7 张表完全一致：
-- ⚠️ 列顺序：4 个公共列必须紧跟 id 之后、业务列之前，不放列尾（与 BaseEntity 字段顺序一致）
--   id          雪花算法在 Java 侧生成（IdType.ASSIGN_ID），DDL 不做 AUTO_INCREMENT
--   create_time / update_time / version 都带 DEFAULT，是 MetaHandler 自动填充之外的双保险
--   没有 create_by / update_by：当前无后台账号体系，填不出真实操作人（见 database-design.md §0）
--   没有 deleted：不启用逻辑删除，停用统一 status = 0
-- ⚠️ 改公共列必须同步：BaseEntity、MybatisPlusMetaHandler、本目录 7 个 SQL、database-design.md
-- ============================================================

CREATE TABLE IF NOT EXISTS `wx_user` (
    `id`              BIGINT       NOT NULL                    COMMENT '主键',
    `create_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间 ',
    `version`         INT          NOT NULL DEFAULT 1          COMMENT '乐观锁版本号',
    `openid`          VARCHAR(64)  NOT NULL                    COMMENT '微信账号在本小程序的唯一 ID，永久不变；登录身份凭据',
    `unionid`         VARCHAR(64)  DEFAULT NULL                COMMENT '个人主体拿不到（需绑开放平台），留可空',
    `phone`           VARCHAR(20)  DEFAULT NULL                COMMENT '联系电话',
    `nickname`        VARCHAR(64)  DEFAULT NULL                COMMENT '昵称',
    `avatar_url`      VARCHAR(512) DEFAULT NULL                COMMENT '头像地址',
    `status`          TINYINT      NOT NULL DEFAULT 1          COMMENT '1 正常 / 0 停用',
    `last_login_time` DATETIME     DEFAULT NULL                COMMENT '最近一次登录时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_openid` (`openid`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '微信用户';
