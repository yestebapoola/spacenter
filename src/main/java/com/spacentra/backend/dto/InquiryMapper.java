package com.spacentra.backend.dto;

import com.spacentra.backend.entity.Inquiry;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE, nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface InquiryMapper {
    Inquiry toEntity(InquiryRequest request);
    InquiryResponse toDto(Inquiry inquiry);
}
