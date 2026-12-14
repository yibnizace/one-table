package com.hjyp.onetable.module.wx.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hjyp.onetable.infrastructure.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;


/**
 * <p>
 * 套餐含哪些菜
 * </p>
 *
 * @author Ace
 * @since 2026-12-14
 */
@Data
@TableName("set_menu_item")
@EqualsAndHashCode(callSuper = true)
public class SetMenuItem extends BaseEntity {

    /**
     * 套餐 ID，指向 set_menu.id（无外键）
     */
    private Long setMenuId;

    /**
     * 菜品 ID，指向 dish.id（无外键）
     */
    private Long dishId;

    /**
     * 这道菜在一桌套餐里几份（每桌份数）
     */
    private Integer quantity;

    /**
     * 套餐内展示顺序
     */
    private Integer sort;
}
