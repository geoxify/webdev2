package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTO used by {@code PUT /api/pets/{id}} for full pet record replacement.
 * Enforces required fields and trimmed-length parity with MySQL {@code CHECK} constraints.
 */
public class PutPetRequest {

    @NotBlank(message = "microchipNumber is required")
    @Size(min = 3, max = 50, message = "microchipNumber must be between 3 and 50 characters")
    @Pattern(regexp = "^\\s*\\S.{1,48}\\S\\s*$", message = "microchipNumber must contain at least 3 non-whitespace characters")
    private String microchipNumber;

    @NotBlank(message = "name is required")
    @Size(max = 100, message = "name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "species is required")
    @Size(max = 50, message = "species must not exceed 50 characters")
    private String species;

    @Size(max = 100, message = "breed must not exceed 100 characters")
    private String breed;

    @Min(value = 0, message = "age must be zero or positive")
    private Integer age;

    @Min(value = 1, message = "ownerId must be a positive ID")
    private Long ownerId;

    public PutPetRequest() {
    }

    public PutPetRequest(String microchipNumber, String name, String species, String breed, Integer age, Long ownerId) {
        this.microchipNumber = microchipNumber;
        this.name = name;
        this.species = species;
        this.breed = breed;
        this.age = age;
        this.ownerId = ownerId;
    }

    public String getMicrochipNumber() {
        return microchipNumber;
    }

    public void setMicrochipNumber(String microchipNumber) {
        this.microchipNumber = microchipNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSpecies() {
        return species;
    }

    public void setSpecies(String species) {
        this.species = species;
    }

    public String getBreed() {
        return breed;
    }

    public void setBreed(String breed) {
        this.breed = breed;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}
