package com.spacentra.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpaceRequest {

    @NotBlank(message = "Space name is required")
    private String name;

    @NotBlank(message = "Space address is required")
    private String address;

    private String description;
    
    private List<String> images;
    
    private String mapUrl;

    @Valid
    @NotNull(message = "Location coordinates are required")
    private LocationDto location;

    @NotNull(message = "Total capacity is required")
    @Min(value = 1, message = "Total capacity must be at least 1")
    private Integer totalCapacity;

    @Min(value = 0, message = "Occupied capacity cannot be negative")
    private Integer occupiedCapacity;
    
    private Integer numberOfFloors;
    private Integer roomsPerFloor;

    private List<String> facilities;

    @Min(value = 0, message = "Rate per day cannot be negative")
    private Double ratePerDay;

    @Min(value = 0, message = "Rate per month cannot be negative")
    private Double ratePerMonth;
    
    @Min(value = 0, message = "Minimum accepted price cannot be negative")
    private Double minimumAcceptedPrice;

    private LocalDate nextAvailableDate;

    private List<String> floorManagerIds;
}
