package com.agri.ticket.service;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.entity.Order;
import com.agri.ticket.mapper.OrderMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

    private final OrderMapper orderMapper;

    public OrderService(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    public Order getOwnedByOrderNo(Long userId, String orderNo) {
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, orderNo)
                .eq(Order::getUserId, userId));
        if (order == null) {
            throw BusinessException.notFound("未找到当前用户的该订单");
        }
        return order;
    }
}
