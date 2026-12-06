package com.example.webdev2.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for partially updating ({@code PATCH /api/owners/{id}}) a clinic pet owner.
 * Only non-null fields are updated.
 */
public class PatchOwnerRequest {

    @Pattern(regexp = ".*\\S.*", message = "firstName must not be blank")
    @Size(max = 50, message = "firstName must not exceed 50 characters")
    private String firstName;

    @Pattern(regexp = ".*\\S.*", message = "lastName must not be blank")
    @Size(max = 50, message = "lastName must not exceed 50 characters")
    private String lastName;

    @Pattern(regexp = "^\\s*[0-9+\\-()][0-9+\\-()\\s]{5,18}[0-9+\\-()]\\s*$", message = "phoneNumber must contain 7 to 20 valid phone characters")
    @Size(min = 7, max = 20, message = "phoneNumber must be between 7 and 20 characters")
    private String phoneNumber;

    public PatchOwnerRequest() {
    }

    public PatchOwnerRequest(String firstName, String lastName, String phoneNumber) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.phoneNumber = phoneNumber;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }
}
