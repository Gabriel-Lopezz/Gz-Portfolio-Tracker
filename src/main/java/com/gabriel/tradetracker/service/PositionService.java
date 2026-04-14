package com.gabriel.tradetracker.service;

import com.gabriel.tradetracker.dto.PnlResponse;
import com.gabriel.tradetracker.dto.PositionResponse;
import com.gabriel.tradetracker.model.Position;
import com.gabriel.tradetracker.repository.PositionRepository;
import com.gabriel.tradetracker.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PositionService {

    private final PositionRepository positionRepository;
    private final TransactionRepository transactionRepository;

    public List<PositionResponse> getAllPositions() {
        return positionRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public List<PnlResponse> getRealizedPnl() {
        return transactionRepository.aggregateRealizedPnl().stream()
                .map(row -> PnlResponse.builder()
                        .ticker((String) row[0])
                        .realizedPnl((BigDecimal) row[1])
                        .build())
                .toList();
    }

    private PositionResponse toResponse(Position p) {
        BigDecimal unrealized = p.getCurrentPrice()
                .subtract(p.getAvgCost())
                .multiply(BigDecimal.valueOf(p.getQuantity()));
        return PositionResponse.builder()
                .ticker(p.getAsset().getTicker())
                .quantity(p.getQuantity())
                .avgCost(p.getAvgCost())
                .currentPrice(p.getCurrentPrice())
                .unrealizedPnl(unrealized)
                .build();
    }
}
