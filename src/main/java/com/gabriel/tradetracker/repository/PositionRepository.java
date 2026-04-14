package com.gabriel.tradetracker.repository;

import com.gabriel.tradetracker.model.Asset;
import com.gabriel.tradetracker.model.Position;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PositionRepository extends JpaRepository<Position, Integer> {

    Optional<Position> findByAsset(Asset asset);
}
