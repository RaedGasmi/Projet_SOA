package com.parkingflow.parkingflow.core.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Entity
@Table(name = "vehicle")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "licensePlate is required")
    @Pattern(regexp = "[0-9]{1,3}-TUN-[0-9]{1,4}", message = "licensePlate must look like 123-TUN-4567")
    @Column(name = "license_plate", nullable = false, unique = true, length = 20)
    private String licensePlate;

    @NotNull(message = "vehicleType is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 20)
    private VehicleType vehicleType;

    @Column(name = "has_subscription", nullable = false)
    private boolean hasSubscription;

    public Vehicle() { }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getLicensePlate() { return licensePlate; }
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }
    public VehicleType getVehicleType() { return vehicleType; }
    public void setVehicleType(VehicleType vehicleType) { this.vehicleType = vehicleType; }
    public boolean isHasSubscription() { return hasSubscription; }
    public void setHasSubscription(boolean hasSubscription) { this.hasSubscription = hasSubscription; }
}
