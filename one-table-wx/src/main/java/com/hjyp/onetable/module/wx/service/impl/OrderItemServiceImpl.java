package com.hjyp.onetable.module.wx.service.impl;

import com.hjyp.onetable.module.wx.entity.OrderItem;
import com.hjyp.onetable.module.wx.mapper.OrderItemMapper;
import com.hjyp.onetable.module.wx.service.OrderItemService;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 订单明细（计价行+快照） 服务实现类
 * </p>
 *
 * @author Ace
 * @since 2026-12-14
 */
@Service
public class OrderItemServiceImpl extends ServiceImpl<OrderItemMapper, OrderItem> implements OrderItemService {

}
