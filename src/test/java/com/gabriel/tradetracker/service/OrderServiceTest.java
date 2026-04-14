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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private AssetRepository assetRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private PositionRepository positionRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private OrderAuditService orderAuditService;

    @InjectMocks
    private OrderService orderService;

    private Asset asset;

    @BeforeEach
    void setUp() {
        asset = Asset.builder()
                .id(1)
                .ticker("AAPL")
                .name("Apple Inc.")
                .assetType(AssetType.EQUITY)
                .build();
    }

    private void stubOrderSave() {
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) o.setId(1);
            return o;
        });
    }

    private void stubPositionAndTxSave() {
        when(positionRepository.save(any(Position.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // --- BUY: new position ---

    @Test
    void submitBuyOrder_newPosition_createsPositionAndTransaction() {
        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.BUY).quantity(10)
                .price(new BigDecimal("150.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.empty());
        stubOrderSave();
        stubPositionAndTxSave();

        OrderResponse response = orderService.submitOrder(request);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.EXECUTED);
        assertThat(response.getAssetId()).isEqualTo(1);
        assertThat(response.getQuantity()).isEqualTo(10);
        verify(positionRepository).save(argThat(p ->
                p.getQuantity() == 10 &&
                p.getAvgCost().compareTo(new BigDecimal("150.00")) == 0));
        verify(transactionRepository).save(any(Transaction.class));
    }

    // --- BUY: existing position, weighted average ---

    @Test
    void submitBuyOrder_existingPosition_updatesWeightedAverage() {
        Position existing = Position.builder()
                .id(1).asset(asset).quantity(10)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("100.00")).build();

        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.BUY).quantity(10)
                .price(new BigDecimal("200.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.of(existing));
        stubOrderSave();
        stubPositionAndTxSave();

        orderService.submitOrder(request);

        // (10*100 + 10*200) / 20 = 150
        verify(positionRepository).save(argThat(p ->
                p.getQuantity() == 20 &&
                p.getAvgCost().compareTo(new BigDecimal("150")) == 0));
    }

    @Test
    void submitBuyOrder_multipleBuys_weightedAverageCostCorrect() {
        // First buy: 10 @ 100 → avg = 100
        Position afterFirst = Position.builder()
                .id(1).asset(asset).quantity(10)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("100.00")).build();

        // Second buy: 20 @ 130 → avg = (10*100 + 20*130)/30 = 3600/30 = 120
        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.BUY).quantity(20)
                .price(new BigDecimal("130.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.of(afterFirst));
        stubOrderSave();
        stubPositionAndTxSave();

        orderService.submitOrder(request);

        verify(positionRepository).save(argThat(p ->
                p.getQuantity() == 30 &&
                p.getAvgCost().compareTo(new BigDecimal("120")) == 0));
    }

    // --- SELL: partial ---

    @Test
    void submitSellOrder_partialQuantity_reducesPositionAvgCostUnchanged() {
        Position existing = Position.builder()
                .id(1).asset(asset).quantity(10)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("100.00")).build();

        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.SELL).quantity(5)
                .price(new BigDecimal("120.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.of(existing));
        stubOrderSave();
        stubPositionAndTxSave();

        OrderResponse response = orderService.submitOrder(request);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.EXECUTED);
        verify(positionRepository).save(argThat(p ->
                p.getQuantity() == 5 &&
                p.getAvgCost().compareTo(new BigDecimal("100.00")) == 0));
    }

    // --- SELL: full quantity ---

    @Test
    void submitSellOrder_fullQuantity_positionReachesZero() {
        Position existing = Position.builder()
                .id(1).asset(asset).quantity(10)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("100.00")).build();

        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.SELL).quantity(10)
                .price(new BigDecimal("150.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.of(existing));
        stubOrderSave();
        stubPositionAndTxSave();

        OrderResponse response = orderService.submitOrder(request);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.EXECUTED);
        verify(positionRepository).save(argThat(p -> p.getQuantity() == 0));
    }

    // --- SELL: insufficient position ---

    @Test
    void submitSellOrder_insufficientPosition_rejectsAndThrows() {
        Position existing = Position.builder()
                .id(1).asset(asset).quantity(5)
                .avgCost(new BigDecimal("100.00"))
                .currentPrice(new BigDecimal("100.00")).build();

        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.SELL).quantity(10)
                .price(new BigDecimal("120.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> orderService.submitOrder(request))
                .isInstanceOf(InsufficientPositionException.class);

        verify(orderAuditService).persistRejected(
                eq(asset), eq(OrderType.SELL), eq(10), eq(new BigDecimal("120.00")));
    }

    @Test
    void submitSellOrder_noPosition_rejectsAndThrows() {
        OrderRequest request = OrderRequest.builder()
                .assetId(1).orderType(OrderType.SELL).quantity(10)
                .price(new BigDecimal("120.00")).build();

        when(assetRepository.findById(1)).thenReturn(Optional.of(asset));
        when(positionRepository.findByAsset(asset)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.submitOrder(request))
                .isInstanceOf(InsufficientPositionException.class);

        verify(orderAuditService).persistRejected(
                eq(asset), eq(OrderType.SELL), eq(10), eq(new BigDecimal("120.00")));
    }

    // --- Unknown asset ---

    @Test
    void submitOrder_unknownAsset_throws404() {
        OrderRequest request = OrderRequest.builder()
                .assetId(999).orderType(OrderType.BUY).quantity(10)
                .price(new BigDecimal("100.00")).build();

        when(assetRepository.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.submitOrder(request))
                .isInstanceOf(EntityNotFoundException.class);
    }

    // --- findById ---

    @Test
    void findById_notFound_throws404() {
        when(orderRepository.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.findById(999))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
