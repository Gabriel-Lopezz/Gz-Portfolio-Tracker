package com.gabriel.tradetracker.dto;

import com.gabriel.tradetracker.model.OrderStatus;
import com.gabriel.tradetracker.model.OrderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderResponse {

    private Integer id;
    private Integer assetId;
    private OrderType orderType;
    private Integer quantity;
    private BigDecimal price;
    private OrderStatus status;
    private Instant createdAt;
    private Instant executedAt;
}
