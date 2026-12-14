package com.hjyp.onetable.module.wx.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hjyp.onetable.infrastructure.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * <p>
 * 订单明细（计价行+快照）
 * </p>
 *
 * @author Ace
 * @since 2026-12-14
 */
@Data
@TableName("order_item")
@EqualsAndHashCode(callSuper = true)
public class OrderItem extends BaseEntity {

    /**
     * 订单 ID，指向 table_order.id（无外键）
     */
    private Long orderId;

    /**
     * 1 单品菜 → dish.id；2 套餐 → set_menu.id。只有这两种，不存「套餐内的菜」
     */
    private Integer itemType;

    /**
     * 多态指向，无外键；允许指向已被删除的商品
     */
    private Long itemId;

    /**
     * 快照：下单时的名称
     */
    private String itemName;

    /**
     * 快照：下单时的封面图
     */
    private String itemCoverUrl;

    /**
     * 快照：单品行取 dish.price，套餐行取 set_menu.price（每桌价）
     */
    private BigDecimal unitPrice;

    /**
     * 每桌几份
     */
    private Integer quantityPerTable;

    /**
     * 最终份数 = quantity_per_table × table_order.table_count
     */
    private Integer quantity;

    /**
     * = unit_price × quantity，冗余便于对账
     */
    private BigDecimal subtotalAmount;

    /**
     * 套餐行必填（应用层保证）：当时含哪些菜的 JSON 数组，如 [{"dish_id":1001,"name":"鸿运乳猪","qty_per_table":1}]；单品行为 NULL
     */
    private String itemSnapshot;
}
