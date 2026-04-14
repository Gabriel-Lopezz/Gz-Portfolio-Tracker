package com.gabriel.tradetracker.dto;

import com.gabriel.tradetracker.model.AssetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssetRequest {

    @NotBlank
    @Size(max = 16)
    private String ticker;

    @NotBlank
    @Size(max = 128)
    private String name;

    @NotNull
    private AssetType assetType;
}
