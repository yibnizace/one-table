package com.hjyp.onetable.module.wx.entity;

import com.hjyp.onetable.infrastructure.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * <p>
 * 单品菜
 * </p>
 *
 * @author Ace
 * @since 2026-12-14
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Dish extends BaseEntity {

    /**
     * 菜品名称
     */
    private String name;

    /**
     * 分类：凉菜 / 热菜 / 汤 / 主食
     */
    private String category;

    /**
     * 单价（元）
     */
    private BigDecimal price;

    /**
     * 封面图 URL，存 MinIO 返回的地址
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
