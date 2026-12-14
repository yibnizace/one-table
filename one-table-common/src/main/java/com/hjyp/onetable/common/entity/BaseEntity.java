package com.hjyp.onetable.common.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 实体基类，所有业务表实体统一继承。
 * <p>
 * 建表约定（继承本类即代表表里必须有这些列，共 4 列）：
 * <pre>
 *   id          BIGINT       主键，雪花算法（ASSIGN_ID，不用 AUTO_INCREMENT）
 *   create_time DATETIME     创建时间，仅插入时填充，之后永不变
 *   update_time DATETIME     更新时间，插入时填充、每次更新自动刷新
 *   version     INT          乐观锁版本号，插入时填 1，之后由插件 +1
 * </pre>
 * <p>
 * 刻意不放的字段：
 * <ul>
 *   <li>create_by / update_by：当前没有后台账号体系，填不出真实操作人，
 *       留着只会恒为 NULL 或写死 "system" 的假审计。二期建了 admin_user 再 ALTER TABLE 加回来。</li>
 *   <li>deleted：不启用逻辑删除，商品停用统一走 status = 0。</li>
 * </ul>
 * <p>
 * 自动填充见 infrastructure 模块的 {@code MybatisPlusMetaHandler}；
 * version 的自增见 {@code MybatisPlusConfig} 注册的 {@code OptimisticLockerInnerInterceptor}。
 */
@Data
public class BaseEntity implements Serializable {

    /** 主键：雪花算法生成 19 位 Long */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 创建时间：只在插入时填充，updateFill 中刻意不出现 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间：插入时和每次更新时都填充 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 乐观锁版本号：插入时由填充器给初值 1。
     * 之后每次更新由 OptimisticLockerInnerInterceptor 生成
     * {@code SET version = 旧值+1 WHERE version = 旧值}，不要在填充器里手动 +1。
     * <p>
     * 这里只标 INSERT（而非 INSERT_UPDATE）：插件负责自增，填充器只负责初值。
     */
    @Version
    @TableField(fill = FieldFill.INSERT)
    private Integer version;
}
