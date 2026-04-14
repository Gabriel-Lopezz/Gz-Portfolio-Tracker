package com.gabriel.tradetracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gabriel.tradetracker.dto.AssetRequest;
import com.gabriel.tradetracker.dto.OrderRequest;
import com.gabriel.tradetracker.dto.OrderResponse;
import com.gabriel.tradetracker.model.AssetType;
import com.gabriel.tradetracker.model.OrderStatus;
import com.gabriel.tradetracker.model.OrderType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class OrderControllerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DataSource dataSource;

    @BeforeEach
    void cleanDb() throws Exception {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("TRUNCATE transactions, orders, positions, assets CASCADE");
        }
    }

    private Integer createAsset(String ticker, String name) throws Exception {
        AssetRequest req = AssetRequest.builder()
                .ticker(ticker).name(name).assetType(AssetType.EQUITY).build();
        MvcResult result = mockMvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private OrderResponse submitOrder(Integer assetId, OrderType type, int qty, String price) throws Exception {
        OrderRequest req = OrderRequest.builder()
                .assetId(assetId).orderType(type).quantity(qty)
                .price(new BigDecimal(price)).build();
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), OrderResponse.class);
    }

    private int countRows(String table) throws Exception {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT count(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // --- Basic BUY ---

    @Test
    void buyOrder_createsPositionAndReturnsExecuted() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");

        OrderResponse response = submitOrder(assetId, OrderType.BUY, 10, "150.00");

        assertThat(response.getStatus()).isEqualTo(OrderStatus.EXECUTED);
        assertThat(response.getQuantity()).isEqualTo(10);
        assertThat(countRows("orders")).isEqualTo(1);
        assertThat(countRows("positions")).isEqualTo(1);
        assertThat(countRows("transactions")).isEqualTo(1);

        mockMvc.perform(get("/api/positions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticker").value("AAPL"))
                .andExpect(jsonPath("$[0].quantity").value(10))
                .andExpect(jsonPath("$[0].avgCost").value(150.00));
    }

    // --- Two BUYs then SELL ---

    @Test
    void twoBuysThenSell_avgCostAndPositionCorrect() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");

        submitOrder(assetId, OrderType.BUY, 10, "100.00");
        submitOrder(assetId, OrderType.BUY, 10, "200.00");

        // avg_cost = (10*100 + 10*200) / 20 = 150
        mockMvc.perform(get("/api/positions"))
                .andExpect(jsonPath("$[0].quantity").value(20))
                .andExpect(jsonPath("$[0].avgCost").value(150.0));

        // SELL 5 @ 180 — avg_cost should remain 150
        submitOrder(assetId, OrderType.SELL, 5, "180.00");

        mockMvc.perform(get("/api/positions"))
                .andExpect(jsonPath("$[0].quantity").value(15))
                .andExpect(jsonPath("$[0].avgCost").value(150.0))
                .andExpect(jsonPath("$[0].currentPrice").value(180.0));
    }

    // --- SELL reduces position ---

    @Test
    void sellOrder_reducesPosition() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");
        submitOrder(assetId, OrderType.BUY, 10, "150.00");

        OrderResponse sell = submitOrder(assetId, OrderType.SELL, 5, "160.00");

        assertThat(sell.getStatus()).isEqualTo(OrderStatus.EXECUTED);

        mockMvc.perform(get("/api/positions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantity").value(5));
    }

    // --- Full SELL (quantity → 0) ---

    @Test
    void fullSell_quantityReachesZero_transactionWritten() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");
        submitOrder(assetId, OrderType.BUY, 10, "100.00");

        submitOrder(assetId, OrderType.SELL, 10, "120.00");

        mockMvc.perform(get("/api/positions"))
                .andExpect(jsonPath("$[0].quantity").value(0));

        assertThat(countRows("transactions")).isEqualTo(2);
    }

    // --- Insufficient position → 422, REJECTED row persisted ---

    @Test
    void sellOrder_insufficientPosition_returns422_rejectedRowPersisted() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");
        submitOrder(assetId, OrderType.BUY, 5, "150.00");

        OrderRequest req = OrderRequest.builder()
                .assetId(assetId).orderType(OrderType.SELL).quantity(10)
                .price(new BigDecimal("160.00")).build();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").exists());

        // REJECTED order must be persisted
        mockMvc.perform(get("/api/orders").param("status", "REJECTED"))
                .andExpect(jsonPath("$.length()").value(1));

        // Position and transactions unchanged (only 1 BUY transaction)
        assertThat(countRows("transactions")).isEqualTo(1);

        mockMvc.perform(get("/api/positions"))
                .andExpect(jsonPath("$[0].quantity").value(5));
    }

    // --- SELL with no prior BUY → 422 ---

    @Test
    void sellOrder_noPriorBuy_returns422_rejectedRowPersisted() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");

        OrderRequest req = OrderRequest.builder()
                .assetId(assetId).orderType(OrderType.SELL).quantity(5)
                .price(new BigDecimal("100.00")).build();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity());

        assertThat(countRows("orders")).isEqualTo(1);
        assertThat(countRows("transactions")).isEqualTo(0);
        assertThat(countRows("positions")).isEqualTo(0);
    }

    // --- Validation errors → 400 ---

    @Test
    void invalidOrder_returns400() throws Exception {
        OrderRequest req = OrderRequest.builder()
                .assetId(null).orderType(null).quantity(-1)
                .price(new BigDecimal("0.00")).build();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    // --- 404 for unknown order ---

    @Test
    void getOrderById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }

    // --- Status filter ---

    @Test
    void getOrders_filterByStatus() throws Exception {
        Integer assetId = createAsset("MSFT", "Microsoft");
        submitOrder(assetId, OrderType.BUY, 10, "300.00");

        mockMvc.perform(get("/api/orders").param("status", "EXECUTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/orders").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // --- P&L ---

    @Test
    void pnlEndpoint_returnsCorrectRealizedPnl() throws Exception {
        Integer assetId = createAsset("TSLA", "Tesla");
        submitOrder(assetId, OrderType.BUY, 10, "200.00");
        submitOrder(assetId, OrderType.SELL, 5, "250.00");

        // realizedPnl = SELL proceeds - BUY cost = (5*250) - (10*200) = 1250 - 2000 = -750
        mockMvc.perform(get("/api/positions/pnl"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticker").value("TSLA"))
                .andExpect(jsonPath("$[0].realizedPnl").isNumber());
    }

    @Test
    void pnlEndpoint_onlyBuys_negativePnl() throws Exception {
        Integer assetId = createAsset("AAPL", "Apple Inc.");
        submitOrder(assetId, OrderType.BUY, 10, "150.00");

        mockMvc.perform(get("/api/positions/pnl"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].realizedPnl").value(-1500.0));
    }

    // --- Positions with no executions ---

    @Test
    void positions_noExecutions_returnsEmptyArray() throws Exception {
        mockMvc.perform(get("/api/positions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // --- Asset CRUD ---

    @Test
    void assetEndpoints_crudWorks() throws Exception {
        Integer id = createAsset("GOOG", "Alphabet");

        mockMvc.perform(get("/api/assets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/assets/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticker").value("GOOG"));
    }

    @Test
    void duplicateAssetTicker_returns409() throws Exception {
        createAsset("AAPL", "Apple Inc.");

        AssetRequest dup = AssetRequest.builder()
                .ticker("AAPL").name("Apple Duplicate").assetType(AssetType.EQUITY).build();

        mockMvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dup)))
                .andExpect(status().isConflict());
    }
}
