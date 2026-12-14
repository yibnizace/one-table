package com.hjyp.onetable.infrastructure.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 公共字段自动填充，配合 {@code BaseEntity} 上的 {@code @TableField(fill = ...)} 使用。
 * <p>
 * <b>维护约定</b>：本类每一条 strictXxxFill 必须与 BaseEntity 上标了 fill 的字段一一对应。
 * 新增公共列时两处都要改，否则会出现「注解登记了却没人赋值」的静默 NULL ——
 * strictInsertFill 不会报错，只会跳过。strict 模式生效需同时满足三个条件：
 * 字段存在、注解的 fill 包含本次操作、传入的 Class 与字段声明类型一致；且字段已有值时不覆盖。
 * <p>
 * <b>version 为什么不在 updateFill 里 +1</b>：
 * 乐观锁由 {@code MybatisPlusConfig} 注册的 {@code OptimisticLockerInnerInterceptor} 负责，
 * 它读实体里的旧 version 生成 {@code SET version = 旧值+1 WHERE version = 旧值}。
 * 若填充器提前把 version 改成新值，WHERE 就拿新值去比数据库里的旧值，
 * 结果永远 0 行更新、乐观锁全部失效。所以这里只给插入初值 1。
 */
@Component
public class MybatisPlusMetaHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "version", Integer.class, 1);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        // 刻意不填 createTime：创建时间一旦写入就永不再变
        // 刻意不填 version：由 OptimisticLockerInnerInterceptor 做 +1 与并发校验
    }
}
