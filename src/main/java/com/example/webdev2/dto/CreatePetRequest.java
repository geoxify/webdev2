package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO used by {@code POST /api/pets} to register a new clinic pet.
 * Excludes server-managed fields such as {@code id}.
 */
public class CreatePetRequest {

    @NotBlank(message = "microchipNumber is required")
    private String microchipNumber;

    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "species is required")
    private String species;

    private String breed;

    @Min(value = 0, message = "age must be zero or positive")
    private Integer age;

    private Long ownerId;

    public CreatePetRequest() {
    }

    public CreatePetRequest(String microchipNumber, String name, String species, String breed, Integer age, Long ownerId) {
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
