package com.parkingflow.parkingflow.core.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

@Entity
@Table(name = "parking_spot")
public class Spot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "code is required")
    @Pattern(regexp = "[A-Z]-[0-9]{2}", message = "code must look like A-01")
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @NotNull(message = "type is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SpotType type;

    @NotNull(message = "hourlyRate is required")
    @DecimalMin(value = "0.50", message = "hourlyRate must be >= 0.50")
    @DecimalMax(value = "50.00", message = "hourlyRate must be <= 50.00")
    @Column(name = "hourly_rate", nullable = false, precision = 6, scale = 2)
    private BigDecimal hourlyRate;

    @NotNull(message = "status is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SpotStatus status = SpotStatus.AVAILABLE;

    public Spot() { }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public SpotType getType() { return type; }
    public void setType(SpotType type) { this.type = type; }
    public BigDecimal getHourlyRate() { return hourlyRate; }
    public void setHourlyRate(BigDecimal hourlyRate) { this.hourlyRate = hourlyRate; }
    public SpotStatus getStatus() { return status; }
    public void setStatus(SpotStatus status) { this.status = status; }
}
