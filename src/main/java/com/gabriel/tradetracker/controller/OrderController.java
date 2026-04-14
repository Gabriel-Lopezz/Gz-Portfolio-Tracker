package com.gabriel.tradetracker.controller;

import com.gabriel.tradetracker.dto.OrderRequest;
import com.gabriel.tradetracker.dto.OrderResponse;
import com.gabriel.tradetracker.model.OrderStatus;
import com.gabriel.tradetracker.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Submit and query trade orders")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a BUY or SELL order for immediate execution")
    @ApiResponse(responseCode = "201", description = "Order executed successfully")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "409", description = "Concurrent modification conflict")
    @ApiResponse(responseCode = "422", description = "Insufficient position for SELL")
    public OrderResponse submit(@Valid @RequestBody OrderRequest request) {
        return orderService.submitOrder(request);
    }

    @GetMapping
    @Operation(summary = "List orders, optionally filtered by status")
    public List<OrderResponse> findAll(@RequestParam(required = false) OrderStatus status) {
        return orderService.findAll(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single order by ID")
    @ApiResponse(responseCode = "200", description = "Order found")
    @ApiResponse(responseCode = "404", description = "Order not found")
    public OrderResponse findById(@PathVariable Integer id) {
        return orderService.findById(id);
    }
}
