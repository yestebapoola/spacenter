package com.spacentra.backend.dto;

import com.spacentra.backend.entity.Complaint;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE, nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ComplaintMapper {
    
    Complaint toEntity(ComplaintRequest request);
    
    ComplaintResponse toDto(Complaint complaint);
}
