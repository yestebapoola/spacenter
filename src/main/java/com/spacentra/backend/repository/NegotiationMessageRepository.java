package com.spacentra.backend.repository;

import com.spacentra.backend.entity.NegotiationMessage;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NegotiationMessageRepository extends MongoRepository<NegotiationMessage, String> {
    List<NegotiationMessage> findByInquiryIdOrderByCreatedAtAsc(String inquiryId);
}
