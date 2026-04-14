package com.gabriel.tradetracker.service;

import com.gabriel.tradetracker.dto.PnlResponse;
import com.gabriel.tradetracker.dto.PositionResponse;
import com.gabriel.tradetracker.model.Asset;
import com.gabriel.tradetracker.model.AssetType;
import com.gabriel.tradetracker.model.Position;
import com.gabriel.tradetracker.repository.PositionRepository;
import com.gabriel.tradetracker.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PositionServiceTest {

    @Mock private PositionRepository positionRepository;
    @Mock private TransactionRepository transactionRepository;

    @InjectMocks
    private PositionService positionService;

    @Test
    void getAllPositions_computesUnrealizedPnl() {
        Asset asset = Asset.builder().id(1).ticker("AAPL").name("Apple").assetType(AssetType.EQUITY).build();
        Position pos = Position.builder()
                .id(1).asset(asset).quantity(10)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("120.00"))
                .build();

        when(positionRepository.findAll()).thenReturn(List.of(pos));

        List<PositionResponse> result = positionService.getAllPositions();

        assertThat(result).hasSize(1);
        PositionResponse r = result.getFirst();
        assertThat(r.getTicker()).isEqualTo("AAPL");
        assertThat(r.getQuantity()).isEqualTo(10);
        // unrealizedPnl = (120 - 100) * 10 = 200
        assertThat(r.getUnrealizedPnl()).isEqualByComparingTo(new BigDecimal("200.00"));
    }

    @Test
    void getAllPositions_emptyList() {
        when(positionRepository.findAll()).thenReturn(List.of());

        assertThat(positionService.getAllPositions()).isEmpty();
    }

    @Test
    void getAllPositions_zeroQuantity_returnsZeroUnrealizedPnl() {
        Asset asset = Asset.builder().id(1).ticker("AAPL").name("Apple").assetType(AssetType.EQUITY).build();
        Position pos = Position.builder()
                .id(1).asset(asset).quantity(0)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("150.00"))
                .build();

        when(positionRepository.findAll()).thenReturn(List.of(pos));

        List<PositionResponse> result = positionService.getAllPositions();
        assertThat(result.getFirst().getUnrealizedPnl()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void getRealizedPnl_returnsMappedResults() {
        Object[] row = new Object[]{"AAPL", new BigDecimal("500.00")};
        when(transactionRepository.aggregateRealizedPnl()).thenReturn(List.of(row));

        List<PnlResponse> result = positionService.getRealizedPnl();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getTicker()).isEqualTo("AAPL");
        assertThat(result.getFirst().getRealizedPnl()).isEqualByComparingTo(new BigDecimal("500.00"));
    }

    @Test
    void getRealizedPnl_emptyTransactions() {
        when(transactionRepository.aggregateRealizedPnl()).thenReturn(List.of());

        assertThat(positionService.getRealizedPnl()).isEmpty();
    }
}
