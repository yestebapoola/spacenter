package com.spacentra.backend.repository;

import com.spacentra.backend.entity.Complaint;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplaintRepository extends MongoRepository<Complaint, String> {
    List<Complaint> findBySpaceId(String spaceId);
    List<Complaint> findByRaisedByStartupId(String startupId);
    List<Complaint> findByAssignedFloorManagerId(String floorManagerId);
    List<Complaint> findBySpaceIdIn(List<String> spaceIds);
}
