package com.famistry.famistry_personnel.migration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import com.famistry.famistry_personnel.model.Person;

/**
 * One-time data migration component to populate createdBy field for existing Person documents
 */
@Component
public class DataMigration implements CommandLineRunner {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Override
    public void run(String... args) throws Exception {
        migratePersonsSetCreatedBy();
    }

    /**
     * Updates all Person documents that don't have a createdBy field
     * Sets createdBy to 'imtiyaz88@gmail.com'
     */
    private void migratePersonsSetCreatedBy() {
        try {
            // First, check total number of persons
            long totalPersons = mongoTemplate.count(new Query(), Person.class);
            System.out.println("📊 Total persons in database: " + totalPersons);

            // Query for documents that don't have createdBy field or have null createdBy
            Query query = new Query(
                new Criteria().orOperator(
                    Criteria.where("createdBy").exists(false),
                    Criteria.where("createdBy").is(null),
                    Criteria.where("createdBy").is("")
                )
            );

            long personsToUpdate = mongoTemplate.count(query, Person.class);
            System.out.println("🔄 Persons needing createdBy update: " + personsToUpdate);

            if (personsToUpdate == 0) {
                System.out.println("✅ All persons already have createdBy field set");
                
                // Debug: Show existing createdBy values
                var allPersons = mongoTemplate.findAll(Person.class);
                System.out.println("📋 Existing createdBy values:");
                for (Person p : allPersons) {
                    System.out.println("   - Person: " + p.getName() + " | createdBy: " + p.getCreatedBy());
                }
                return;
            }

            // Update createdBy field
            Update update = new Update().set("createdBy", "imtiyaz88@gmail.com");
            var result = mongoTemplate.updateMulti(query, update, Person.class);

            System.out.println("✅ Migration completed: Updated " + result.getModifiedCount() 
                + " Person documents with createdBy = 'imtiyaz88@gmail.com'");
                
            // Verify the update
            var updatedPersons = mongoTemplate.findAll(Person.class);
            System.out.println("✓ Verification - All persons after migration:");
            for (Person p : updatedPersons) {
                System.out.println("   - Person: " + p.getName() + " | createdBy: " + p.getCreatedBy());
            }
        } catch (Exception e) {
            System.err.println("❌ Migration failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}

