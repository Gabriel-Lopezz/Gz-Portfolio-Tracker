package com.gabriel.tradetracker.service;

import com.gabriel.tradetracker.dto.AssetRequest;
import com.gabriel.tradetracker.dto.AssetResponse;
import com.gabriel.tradetracker.model.Asset;
import com.gabriel.tradetracker.repository.AssetRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AssetService {

    private final AssetRepository assetRepository;

    public AssetResponse create(AssetRequest request) {
        Asset asset = Asset.builder()
                .ticker(request.getTicker().toUpperCase())
                .name(request.getName())
                .assetType(request.getAssetType())
                .build();
        asset = assetRepository.save(asset);
        return toResponse(asset);
    }

    public List<AssetResponse> findAll() {
        return assetRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public AssetResponse findById(Integer id) {
        return assetRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new EntityNotFoundException("Asset not found: " + id));
    }

    private AssetResponse toResponse(Asset a) {
        return AssetResponse.builder()
                .id(a.getId())
                .ticker(a.getTicker())
                .name(a.getName())
                .assetType(a.getAssetType())
                .build();
    }
}
