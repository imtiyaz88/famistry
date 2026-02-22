package com.famistry.famistry_personnel.controller;

import java.net.URI;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.famistry.famistry_personnel.model.Person;
import com.famistry.famistry_personnel.model.Relationship;
import com.famistry.famistry_personnel.dto.PersonDto;
import com.famistry.famistry_personnel.service.PersonService;

@RestController
@RequestMapping("/api/person")
@Tag(name = "Person Management", description = "APIs for managing family tree persons")
public class PersonController {
    private final PersonService svc;

    public PersonController(PersonService svc) { this.svc = svc; }

    @PostMapping
    @Operation(summary = "Create a new person", description = "Creates a new person in the family tree. The createdBy field is automatically set to the logged-in user's email.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Person created successfully",
            content = @Content(schema = @Schema(implementation = Person.class))),
        @ApiResponse(responseCode = "400", description = "Invalid person data"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public ResponseEntity<Person> create(@Valid @RequestBody Person p) {
        Person created = svc.create(p);
        return ResponseEntity.created(URI.create("/api/people/" + created.getId())).body(created);
    }

    @GetMapping
    @Operation(summary = "Get all persons", description = "Retrieves all persons created by the logged-in user")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Persons retrieved successfully",
            content = @Content(schema = @Schema(implementation = Person.class))),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    public List<Person> list() { return svc.findAllForCurrentUser(); }

    @GetMapping("/{id}")
    @Operation(summary = "Get a specific person", description = "Retrieves a person by ID if it belongs to the logged-in user")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Person found",
            content = @Content(schema = @Schema(implementation = Person.class))),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found or does not belong to current user")
    })
    public ResponseEntity<Person> get(
        @Parameter(description = "Person ID", required = true)
        @PathVariable String id) {
        return svc.findByIdForCurrentUser(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a person", description = "Updates an existing person's information. The createdBy field is preserved and cannot be changed.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Person updated successfully",
            content = @Content(schema = @Schema(implementation = Person.class))),
        @ApiResponse(responseCode = "400", description = "Invalid person data"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found")
    })
    public ResponseEntity<Person> update(
        @Parameter(description = "Person ID", required = true)
        @PathVariable String id, 
        @Valid @RequestBody Person p) {
        return svc.findByIdForCurrentUser(id)
            .map(existing -> ResponseEntity.ok(svc.update(id, p)))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a person", description = "Deletes a person from the family tree. The person must not have any relationships.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "Person deleted successfully"),
        @ApiResponse(responseCode = "400", description = "Person has relationships that must be removed first"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found")
    })
    public ResponseEntity<?> delete(
        @Parameter(description = "Person ID", required = true)
        @PathVariable String id) {
        // First check if the person belongs to the current user
        if (svc.findByIdForCurrentUser(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        try {
            svc.delete(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{id}/relationships")
    @Operation(summary = "Add a relationship", description = "Adds a relationship from this person to another person")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Relationship added successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found")
    })
    public ResponseEntity<?> addRelationship(
        @Parameter(description = "Source person ID", required = true)
        @PathVariable String id, 
        @RequestBody Relationship rel) {
        // Verify the person belongs to the current user
        if (svc.findByIdForCurrentUser(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return svc.addRelationship(id, rel).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}/relationships/{targetId}")
    @Operation(summary = "Remove a relationship", description = "Removes a relationship from this person to another person")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Relationship removed successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found")
    })
    public ResponseEntity<?> removeRelationship(
        @Parameter(description = "Source person ID", required = true)
        @PathVariable String id, 
        @Parameter(description = "Target person ID", required = true)
        @PathVariable String targetId) {
        // Verify the person belongs to the current user
        if (svc.findByIdForCurrentUser(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return svc.removeRelationship(id, targetId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/graph")
    @Operation(summary = "Get family tree graph", description = "Retrieves the family tree structure rooted at this person with specified depth")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Family tree retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found")
    })
    public ResponseEntity<?> graph(
        @Parameter(description = "Root person ID", required = true)
        @PathVariable String id, 
        @Parameter(description = "Tree depth (0 for just root, 1 for children, etc.)", required = false)
        @RequestParam(defaultValue = "1") int depth) {
        // Verify the person belongs to the current user
        if (svc.findByIdForCurrentUser(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(svc.graph(id, Math.max(0, depth)));
    }

    @GetMapping("/{id}/relations/{rel}")
    @Operation(summary = "Get family relations", description = "Retrieves specific family relations (parents, children, siblings, grandparents, grandchildren, cousins, parents-siblings)")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Relations retrieved successfully"),
        @ApiResponse(responseCode = "400", description = "Unknown relation type"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "404", description = "Person not found")
    })
    public ResponseEntity<?> relations(
        @Parameter(description = "Person ID", required = true)
        @PathVariable String id, 
        @Parameter(description = "Relation type: parents, children, siblings, grandparents, grandchildren, cousins, parents-siblings", required = true)
        @PathVariable String rel) {
        // Verify the person belongs to the current user
        if (svc.findByIdForCurrentUser(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        switch (rel.toLowerCase()) {
            case "parents":
                return ResponseEntity.ok(svc.parents(id));
            case "children":
                return ResponseEntity.ok(svc.children(id));
            case "siblings":
                return ResponseEntity.ok(svc.siblings(id));
            case "grandparents":
                return ResponseEntity.ok(svc.grandparents(id));
            case "grandchildren":
                return ResponseEntity.ok(svc.grandchildren(id));
            case "parents-siblings":
            case "parentsiblings":
                return ResponseEntity.ok(svc.parentsSiblings(id));
            case "cousins":
                return ResponseEntity.ok(svc.cousins(id));
            default:
                return ResponseEntity.badRequest().body("Unknown relation: " + rel);
        }
    }
}
