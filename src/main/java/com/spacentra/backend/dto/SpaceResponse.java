package com.spacentra.backend.dto;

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
public class SpaceResponse {
    private String id;
    private String ownerId;
    private String name;
    private String address;
    private String description;
    private List<String> images;
    private String mapUrl;
    private LocationDto location;
    
    private Integer totalCapacity;
    private Integer occupiedCapacity;
    
    private Integer numberOfFloors;
    private Integer roomsPerFloor;
    
    private List<String> facilities;
    
    private Double ratePerDay;
    private Double ratePerMonth;
    private Double minimumAcceptedPrice;
    
    private Integer availableSeatsNow;
    private LocalDate nextAvailableDate;
    
    private List<String> floorManagerIds;
}
