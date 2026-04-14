package com.gabriel.tradetracker.dto;

import com.gabriel.tradetracker.model.AssetType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssetResponse {

    private Integer id;
    private String ticker;
    private String name;
    private AssetType assetType;
}
