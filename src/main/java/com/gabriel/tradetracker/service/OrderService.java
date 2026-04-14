package com.gabriel.tradetracker.service;

import com.gabriel.tradetracker.dto.OrderRequest;
import com.gabriel.tradetracker.dto.OrderResponse;
import com.gabriel.tradetracker.exception.InsufficientPositionException;
import com.gabriel.tradetracker.model.*;
import com.gabriel.tradetracker.repository.AssetRepository;
import com.gabriel.tradetracker.repository.OrderRepository;
import com.gabriel.tradetracker.repository.PositionRepository;
import com.gabriel.tradetracker.repository.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final AssetRepository assetRepository;
    private final OrderRepository orderRepository;
    private final PositionRepository positionRepository;
    private final TransactionRepository transactionRepository;
    private final OrderAuditService orderAuditService;

    @Transactional
    public OrderResponse submitOrder(OrderRequest request) {
        // 1. Look up asset
        Asset asset = assetRepository.findById(request.getAssetId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Asset not found: " + request.getAssetId()));

        // 2. For SELL, validate position — persist REJECTED in separate tx on failure
        if (request.getOrderType() == OrderType.SELL) {
            Position pos = positionRepository.findByAsset(asset).orElse(null);
            if (pos == null || pos.getQuantity() < request.getQuantity()) {
                orderAuditService.persistRejected(
                        asset, request.getOrderType(), request.getQuantity(), request.getPrice());
                throw new InsufficientPositionException(
                        "Insufficient position for " + asset.getTicker() +
                                ": requested " + request.getQuantity() +
                                ", available " + (pos == null ? 0 : pos.getQuantity()));
            }
        }

        // 3. Persist order as PENDING
        Order order = Order.builder()
                .asset(asset)
                .orderType(request.getOrderType())
                .quantity(request.getQuantity())
                .price(request.getPrice())
                .status(OrderStatus.PENDING)
                .build();
        order = orderRepository.save(order);

        // 4. Update position (upsert: create on first BUY, update otherwise)
        Position position = positionRepository.findByAsset(asset).orElse(null);

        if (request.getOrderType() == OrderType.BUY) {
            if (position == null) {
                position = Position.builder()
                        .asset(asset)
                        .quantity(request.getQuantity())
                        .avgCost(request.getPrice())
                        .currentPrice(request.getPrice())
                        .lastUpdated(Instant.now())
                        .build();
            } else {
                BigDecimal totalCost = position.getAvgCost()
                        .multiply(BigDecimal.valueOf(position.getQuantity()))
                        .add(request.getPrice().multiply(BigDecimal.valueOf(request.getQuantity())));
                int newQty = position.getQuantity() + request.getQuantity();
                BigDecimal newAvg = totalCost.divide(BigDecimal.valueOf(newQty), MathContext.DECIMAL64);
                position.setQuantity(newQty);
                position.setAvgCost(newAvg);
                position.setCurrentPrice(request.getPrice());
                position.setLastUpdated(Instant.now());
            }
        } else {
            position.setQuantity(position.getQuantity() - request.getQuantity());
            position.setCurrentPrice(request.getPrice());
            position.setLastUpdated(Instant.now());
        }
        positionRepository.save(position);

        // 5. Persist transaction
        Transaction transaction = Transaction.builder()
                .order(order)
                .asset(asset)
                .orderType(request.getOrderType())
                .quantity(request.getQuantity())
                .price(request.getPrice())
                .executedAt(Instant.now())
                .build();
        transactionRepository.save(transaction);

        // 6. Mark order as EXECUTED
        order.setStatus(OrderStatus.EXECUTED);
        order.setExecutedAt(Instant.now());
        order = orderRepository.save(order);

        return toResponse(order);
    }

    public List<OrderResponse> findAll(OrderStatus status) {
        List<Order> orders = (status != null)
                ? orderRepository.findByStatus(status)
                : orderRepository.findAll();
        return orders.stream().map(this::toResponse).toList();
    }

    public OrderResponse findById(Integer id) {
        return orderRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new EntityNotFoundException("Order not found: " + id));
    }

    private OrderResponse toResponse(Order o) {
        return OrderResponse.builder()
                .id(o.getId())
                .assetId(o.getAsset().getId())
                .orderType(o.getOrderType())
                .quantity(o.getQuantity())
                .price(o.getPrice())
                .status(o.getStatus())
                .createdAt(o.getCreatedAt())
                .executedAt(o.getExecutedAt())
                .build();
    }
}
