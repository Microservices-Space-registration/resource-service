package com.proyecto.resource.repository;

import com.proyecto.resource.domain.Space;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SpaceRepository extends MongoRepository<Space, String> {
}
