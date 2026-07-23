package com.spacentra.backend.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "spaces")
@CompoundIndexes({
    @CompoundIndex(name = "search_idx", def = "{'ratePerMonth': 1, 'availableSeats': 1}")
})
public class Space {

    @Id
    private String id;
    
    private String ownerId;
    private String name;
    private String address;
    private String description;
    private List<String> images;
    private String mapUrl;
    private Location location;
    
    private Integer totalCapacity;
    private Integer occupiedCapacity;
    private Integer availableSeats;
    
    private Integer numberOfFloors;
    private Integer roomsPerFloor;
    
    private LocalDate nextAvailableDate;
    
    private List<String> facilities;
    
    private Double ratePerDay;
    private Double ratePerMonth;
    
    private Double minimumAcceptedPrice;
    
    private List<String> floorManagerIds;
}
