package com.spacentra.backend.repository;

import com.spacentra.backend.entity.Space;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SpaceRepository extends MongoRepository<Space, String>, SpaceRepositoryCustom {
    List<Space> findByOwnerId(String ownerId);
}
