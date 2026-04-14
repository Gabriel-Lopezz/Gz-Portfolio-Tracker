package com.gabriel.tradetracker.controller;

import com.gabriel.tradetracker.dto.AssetRequest;
import com.gabriel.tradetracker.dto.AssetResponse;
import com.gabriel.tradetracker.service.AssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/assets")
@RequiredArgsConstructor
@Tag(name = "Assets", description = "Register and query tradeable assets")
public class AssetController {

    private final AssetService assetService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new asset")
    @ApiResponse(responseCode = "201", description = "Asset created")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "409", description = "Duplicate ticker")
    public AssetResponse create(@Valid @RequestBody AssetRequest request) {
        return assetService.create(request);
    }

    @GetMapping
    @Operation(summary = "List all registered assets")
    public List<AssetResponse> findAll() {
        return assetService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get asset by ID")
    @ApiResponse(responseCode = "200", description = "Asset found")
    @ApiResponse(responseCode = "404", description = "Asset not found")
    public AssetResponse findById(@PathVariable Integer id) {
        return assetService.findById(id);
    }
}
