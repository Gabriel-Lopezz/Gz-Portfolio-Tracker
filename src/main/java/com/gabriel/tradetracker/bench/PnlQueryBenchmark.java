package com.gabriel.tradetracker.bench;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.math.BigDecimal;
import java.sql.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class PnlQueryBenchmark {

    private Connection connection;

    @Param({"jdbc:postgresql://localhost:5432/trade_tracker"})
    private String jdbcUrl;

    @Setup(Level.Trial)
    public void setUp() throws Exception {
        connection = DriverManager.getConnection(jdbcUrl, "trader", "trader");

        try (Statement stmt = connection.createStatement()) {
            stmt.execute("TRUNCATE transactions, orders, positions, assets CASCADE");

            // Insert 100 assets
            for (int i = 1; i <= 100; i++) {
                stmt.execute("INSERT INTO assets (ticker, name, asset_type) VALUES " +
                        "('T" + i + "', 'Asset " + i + "', 'EQUITY')");
            }

            // Insert a dummy order to satisfy FK
            stmt.execute("INSERT INTO orders (asset_id, order_type, quantity, price, status) VALUES " +
                    "(1, 'BUY', 1, 1.0, 'EXECUTED')");
        }

        // Seed 10,000 transactions
        String sql = "INSERT INTO transactions (order_id, asset_id, order_type, quantity, price) VALUES (1, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            for (int i = 0; i < 10_000; i++) {
                ps.setInt(1, rng.nextInt(1, 101));
                ps.setString(2, rng.nextBoolean() ? "BUY" : "SELL");
                ps.setInt(3, rng.nextInt(1, 1000));
                ps.setBigDecimal(4, BigDecimal.valueOf(rng.nextDouble(1, 500)).setScale(4, java.math.RoundingMode.HALF_UP));
                ps.addBatch();
                if (i % 1000 == 0) ps.executeBatch();
            }
            ps.executeBatch();
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() throws Exception {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Benchmark
    public Object pnlAggregationQuery() throws Exception {
        String sql = """
                SELECT a.ticker,
                       SUM(CASE WHEN t.order_type = 'SELL' THEN t.quantity * t.price ELSE -t.quantity * t.price END) AS realized_pnl
                FROM transactions t
                JOIN assets a ON a.id = t.asset_id
                GROUP BY a.ticker
                """;
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            int count = 0;
            while (rs.next()) count++;
            return count;
        }
    }

    public static void main(String[] args) throws Exception {
        Options opt = new OptionsBuilder()
                .include(PnlQueryBenchmark.class.getSimpleName())
                .build();
        new Runner(opt).run();
    }
}
