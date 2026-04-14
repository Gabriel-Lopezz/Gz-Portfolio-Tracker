package com.gabriel.tradetracker.service;

import com.gabriel.tradetracker.model.Asset;
import com.gabriel.tradetracker.model.Order;
import com.gabriel.tradetracker.model.OrderStatus;
import com.gabriel.tradetracker.model.OrderType;
import com.gabriel.tradetracker.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class OrderAuditService {

    private final OrderRepository orderRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Order persistRejected(Asset asset, OrderType orderType, Integer quantity, BigDecimal price) {
        Order rejected = Order.builder()
                .asset(asset)
                .orderType(orderType)
                .quantity(quantity)
                .price(price)
                .status(OrderStatus.REJECTED)
                .build();
        return orderRepository.save(rejected);
    }
}
