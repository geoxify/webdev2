package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;

/**
 * Request DTO used by {@code PUT /api/pets/{id}} (full replacement) and
 * {@code PATCH /api/pets/{id}} (partial update of non-null fields).
 */
public class UpdatePetRequest {

    private String microchipNumber;
    private String name;
    private String species;
    private String breed;

    @Min(value = 0, message = "age must be zero or positive")
    private Integer age;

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
