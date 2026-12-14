package com.hjyp.onetable.module.wx.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hjyp.onetable.infrastructure.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * <p>
 * 酒席套餐
 * </p>
 *
 * @author Ace
 * @since 2026-12-14
 */
@Data
@TableName("set_menu")
@EqualsAndHashCode(callSuper = true)
public class SetMenu extends BaseEntity {

    /**
     * 套餐名
     */
    private String name;

    /**
     * 套餐价
     */
    private BigDecimal price;

    /**
     * 含几道菜
     */
    private Integer dishCount;

    /**
     * 喜宴 / 寿宴 / 满月 / 商务
     */
    private String type;

    /**
     * 封面图 URL
     */
    private String coverUrl;

    /**
     * 简介
     */
    private String description;

    /**
     * 1 上架 / 0 下架
     */
    private Integer status;

    /**
     * 排序值，越小越靠前
     */
    private Integer sort;
}
