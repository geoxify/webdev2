package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTO used by {@code PATCH /api/pets/{id}} (partial update of non-null fields).
 * Full replacement ({@code PUT /api/pets/{id}}) uses {@link PutPetRequest}.
 */
public class UpdatePetRequest {

    @Pattern(regexp = "^\\s*\\S.{1,48}\\S\\s*$", message = "microchipNumber must contain at least 3 non-whitespace characters")
    @Size(min = 3, max = 50, message = "microchipNumber must be between 3 and 50 characters")
    private String microchipNumber;

    @Pattern(regexp = ".*\\S.*", message = "name must not be blank")
    @Size(max = 100, message = "name must not exceed 100 characters")
    private String name;

    @Pattern(regexp = ".*\\S.*", message = "species must not be blank")
    @Size(max = 50, message = "species must not exceed 50 characters")
    private String species;

    @Size(max = 100, message = "breed must not exceed 100 characters")
    private String breed;

    @Min(value = 0, message = "age must be zero or positive")
    private Integer age;

    @Min(value = 1, message = "ownerId must be a positive ID")
    private Long ownerId;

    public UpdatePetRequest() {
    }

    public UpdatePetRequest(String microchipNumber, String name, String species, String breed, Integer age, Long ownerId) {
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
