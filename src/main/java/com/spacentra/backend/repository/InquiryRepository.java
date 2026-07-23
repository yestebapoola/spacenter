package com.spacentra.backend.repository;

import com.spacentra.backend.entity.Inquiry;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InquiryRepository extends MongoRepository<Inquiry, String> {
    List<Inquiry> findByStartupId(String startupId);
    List<Inquiry> findBySpaceIdIn(List<String> spaceIds);
}
