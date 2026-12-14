package com.hjyp.onetable.module.wx.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hjyp.onetable.infrastructure.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * <p>
 * 酒席订单主表
 * </p>
 *
 * @author Ace
 * @since 2026-12-14
 */
@Data
@TableName("table_order")
@EqualsAndHashCode(callSuper = true)
public class TableOrder extends BaseEntity {

    /**
     * 业务单号
     */
    private String orderNo;

    /**
     * 下单用户，指向 wx_user.id（无外键）
     */
    private Long userId;

    /**
     * 桌数
     */
    private Integer tableCount;

    /**
     * 商品合计
     */
    private BigDecimal totalAmount;

    /**
     * 优惠金额
     */
    private BigDecimal discountAmount;

    /**
     * 应付金额
     */
    private BigDecimal payAmount;

    /**
     * 状态机：0 已取消 / 10 待确认 / 20 已确认 / 30 服务中 / 40 已完成
     */
    private Integer status;

    /**
     * 0 未支付 / 1 已支付 / 2 已退款
     */
    private Integer payStatus;

    /**
     * 联系人姓名
     */
    private String contactName;

    /**
     * 手填联系电话，默认带出 wx_user.phone 但允许改；订单快照
     */
    private String contactPhone;

    /**
     * 上门制作时间
     */
    private LocalDateTime serviceTime;

    /**
     * 1 午宴 / 2 晚宴
     */
    private Integer servicePeriod;

    /**
     * 省
     */
    private String province;

    /**
     * 市
     */
    private String city;

    /**
     * 区/县
     */
    private String district;

    /**
     * 详细地址
     */
    private String addressDetail;

    /**
     * 经度，便于以后派单/导航
     */
    private BigDecimal longitude;

    /**
     * 纬度
     */
    private BigDecimal latitude;

    /**
     * 用户备注
     */
    private String remark;

    /**
     * 商家确认时间
     */
    private LocalDateTime confirmTime;

    /**
     * 取消时间
     */
    private LocalDateTime cancelTime;

    /**
     * 完成时间
     */
    private LocalDateTime finishTime;
}
