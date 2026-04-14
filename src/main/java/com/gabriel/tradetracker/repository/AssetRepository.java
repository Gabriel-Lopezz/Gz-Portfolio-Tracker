package com.gabriel.tradetracker.repository;

import com.gabriel.tradetracker.model.Asset;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetRepository extends JpaRepository<Asset, Integer> {
}
