package com.spacentra.backend.repository;

import com.spacentra.backend.entity.Space;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SpaceRepositoryCustom {
    Page<Space> searchSpaces(
            Double minBudget, 
            Double maxBudget, 
            Integer teamSize, 
            List<String> facilities, 
            Double lat, 
            Double lng, 
            Double radiusKm, 
            Pageable pageable
    );
    
    boolean reserveSeats(String spaceId, int seatsToBook);
    
    void releaseSeats(String spaceId, int seatsToRelease);
}
