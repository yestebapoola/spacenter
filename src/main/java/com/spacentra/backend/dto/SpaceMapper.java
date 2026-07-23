package com.spacentra.backend.dto;

import com.spacentra.backend.entity.Location;
import com.spacentra.backend.entity.Space;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE, nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface SpaceMapper {
    
    Space toEntity(SpaceRequest spaceRequest);
    
    @Mapping(target = "availableSeatsNow", source = "availableSeats")
    SpaceResponse toDto(Space space);
    
    void updateEntityFromDto(SpaceRequest spaceRequest, @MappingTarget Space space);

    @AfterMapping
    default void setCoordinates(@MappingTarget Space space) {
        if (space.getLocation() != null && space.getLocation().getLat() != null && space.getLocation().getLng() != null) {
            space.getLocation().setCoordinates(new double[]{space.getLocation().getLng(), space.getLocation().getLat()});
        }
    }
}
