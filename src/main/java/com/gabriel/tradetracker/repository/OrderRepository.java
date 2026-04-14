package com.gabriel.tradetracker.repository;

import com.gabriel.tradetracker.model.Order;
import com.gabriel.tradetracker.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Integer> {

    List<Order> findByStatus(OrderStatus status);
}
