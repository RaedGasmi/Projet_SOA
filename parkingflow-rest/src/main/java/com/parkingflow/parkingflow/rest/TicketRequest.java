package com.parkingflow.parkingflow.rest;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import com.parkingflow.parkingflow.core.model.TicketStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Input DTO for POST/PUT /tickets (references spot and vehicle by id). */
public class TicketRequest {
    @NotNull(message = "spotId is required")
    public Long spotId;

    @NotNull(message = "vehicleId is required")
    public Long vehicleId;

    @NotNull(message = "entryTime is required")
    public LocalDateTime entryTime;

    public LocalDateTime exitTime;

    @DecimalMin(value = "0", message = "amountPaid must be >= 0")
    public BigDecimal amountPaid;

    public TicketStatus status;
}
