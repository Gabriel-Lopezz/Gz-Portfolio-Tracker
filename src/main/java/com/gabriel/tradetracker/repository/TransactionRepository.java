package com.gabriel.tradetracker.repository;

import com.gabriel.tradetracker.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Integer> {

    @Query("""
            SELECT t.asset.ticker,
                   SUM(CASE WHEN t.orderType = com.gabriel.tradetracker.model.OrderType.SELL
                            THEN t.quantity * t.price
                            ELSE -t.quantity * t.price END)
            FROM Transaction t
            GROUP BY t.asset.ticker
            """)
    List<Object[]> aggregateRealizedPnl();
}
