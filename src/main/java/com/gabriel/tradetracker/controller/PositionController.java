package com.gabriel.tradetracker.controller;

import com.gabriel.tradetracker.dto.PnlResponse;
import com.gabriel.tradetracker.dto.PositionResponse;
import com.gabriel.tradetracker.service.PositionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/positions")
@RequiredArgsConstructor
@Tag(name = "Positions", description = "Query current positions and P&L")
public class PositionController {

    private final PositionService positionService;

    @GetMapping
    @Operation(summary = "List all current positions with unrealized P&L")
    public List<PositionResponse> getAll() {
        return positionService.getAllPositions();
    }

    @GetMapping("/pnl")
    @Operation(summary = "Get realized P&L per asset from the transaction ledger")
    public List<PnlResponse> getPnl() {
        return positionService.getRealizedPnl();
    }
}
