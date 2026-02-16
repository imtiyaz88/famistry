package com.famistry.famistry_personnel.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.famistry.famistry_personnel.model.Person;

public interface PersonRepository extends MongoRepository<Person, String> {
    /**
     * Find all persons created by a specific user
     */
    List<Person> findByCreatedBy(String createdBy);
    
    /**
     * Find a person by ID and createdBy (user-scoped fetch)
     */
    Optional<Person> findByIdAndCreatedBy(String id, String createdBy);
}

