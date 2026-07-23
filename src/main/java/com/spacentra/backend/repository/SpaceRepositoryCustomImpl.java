package com.spacentra.backend.repository;

import com.spacentra.backend.entity.Space;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

@RequiredArgsConstructor
public class SpaceRepositoryCustomImpl implements SpaceRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<Space> searchSpaces(Double minBudget, Double maxBudget, Integer teamSize, List<String> facilities, Double lat, Double lng, Double radiusKm, Pageable pageable) {
        Query query = new Query();

        if (minBudget != null || maxBudget != null) {
            Criteria budgetCriteria = Criteria.where("ratePerMonth");
            if (minBudget != null) budgetCriteria.gte(minBudget);
            if (maxBudget != null) budgetCriteria.lte(maxBudget);
            query.addCriteria(budgetCriteria);
        }

        if (teamSize != null) {
            query.addCriteria(Criteria.where("availableSeats").gte(teamSize));
        }

        if (facilities != null && !facilities.isEmpty()) {
            query.addCriteria(Criteria.where("facilities").all(facilities));
        }

        if (lat != null && lng != null && radiusKm != null) {
            org.springframework.data.mongodb.core.geo.GeoJsonPoint locationPoint = 
                    new org.springframework.data.mongodb.core.geo.GeoJsonPoint(lng, lat);
            query.addCriteria(Criteria.where("location.coordinates").near(locationPoint).maxDistance(radiusKm * 1000));
        }

        long total = mongoTemplate.count(query, Space.class);
        
        query.with(pageable);
        List<Space> spaces = mongoTemplate.find(query, Space.class);
        
        return new PageImpl<>(spaces, pageable, total);
    }

    @Override
    public boolean reserveSeats(String spaceId, int seatsToBook) {
        Query query = new Query(
                Criteria.where("_id").is(spaceId)
                        .and("availableSeats").gte(seatsToBook)
        );

        org.springframework.data.mongodb.core.query.Update update = new org.springframework.data.mongodb.core.query.Update()
                .inc("occupiedCapacity", seatsToBook)
                .inc("availableSeats", -seatsToBook);

        Space updatedSpace = mongoTemplate.findAndModify(query, update, Space.class);
        return updatedSpace != null;
    }

    @Override
    public void releaseSeats(String spaceId, int seatsToRelease) {
        Query query = new Query(Criteria.where("_id").is(spaceId));

        org.springframework.data.mongodb.core.query.Update update = new org.springframework.data.mongodb.core.query.Update()
                .inc("occupiedCapacity", -seatsToRelease)
                .inc("availableSeats", seatsToRelease);

        mongoTemplate.findAndModify(query, update, Space.class);
    }
}
