package com.spacentra.backend.dto;

import com.spacentra.backend.entity.Booking;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE, nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface BookingMapper {
    
    Booking toEntity(BookingRequest request);
    
    BookingResponse toDto(Booking booking);
}
