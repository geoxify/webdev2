package com.example.webdev2.security;

import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.PetRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Central authorization and object-ownership helper referenced by {@code @PreAuthorize}
 * expressions and service/controller boundaries.
 */
@Component("clinicAccessGuard")
public class ClinicAccessGuard {

    private final PetRepository petRepository;
    private final AppointmentRepository appointmentRepository;

    public ClinicAccessGuard(PetRepository petRepository,
                             AppointmentRepository appointmentRepository) {
        this.petRepository = petRepository;
        this.appointmentRepository = appointmentRepository;
    }

    public boolean isManager(Authentication auth) {
        return hasRole(auth, "ROLE_MANAGER");
    }

    public boolean isReader(Authentication auth) {
        return hasRole(auth, "ROLE_READER");
    }

    public boolean isManagerOrReader(Authentication auth) {
        return isManager(auth) || isReader(auth);
    }

    public boolean isOwnerRole(Authentication auth) {
        return hasRole(auth, "ROLE_OWNER");
    }

    public Long getAuthenticatedOwnerId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof ClinicUserPrincipal principal) {
            return principal.getOwnerId();
        }
        return null;
    }

    public boolean canReadOwner(Authentication auth, Long ownerId) {
        if (isManagerOrReader(auth)) {
            return true;
        }
        Long principalOwnerId = getAuthenticatedOwnerId(auth);
        return isOwnerRole(auth) && principalOwnerId != null && Objects.equals(principalOwnerId, ownerId);
    }

    public boolean canModifyOwner(Authentication auth, Long ownerId) {
        if (isManager(auth)) {
            return true;
        }
        Long principalOwnerId = getAuthenticatedOwnerId(auth);
        return isOwnerRole(auth) && principalOwnerId != null && Objects.equals(principalOwnerId, ownerId);
    }

    public boolean canReadPet(Authentication auth, Long petId) {
        if (isManagerOrReader(auth)) {
            return true;
        }
        Long principalOwnerId = getAuthenticatedOwnerId(auth);
        return isOwnerRole(auth)
                && principalOwnerId != null
                && petId != null
                && petRepository.existsByIdAndOwnerId(petId, principalOwnerId);
    }

    public boolean canModifyPet(Authentication auth, Long petId) {
        if (isManager(auth)) {
            return true;
        }
        Long principalOwnerId = getAuthenticatedOwnerId(auth);
        return isOwnerRole(auth)
                && principalOwnerId != null
                && petId != null
                && petRepository.existsByIdAndOwnerId(petId, principalOwnerId);
    }

    public boolean canReadAppointment(Authentication auth, Long appointmentId) {
        if (isManagerOrReader(auth)) {
            return true;
        }
        Long principalOwnerId = getAuthenticatedOwnerId(auth);
        return isOwnerRole(auth)
                && principalOwnerId != null
                && appointmentId != null
                && appointmentRepository.existsByIdAndPetOwnerId(appointmentId, principalOwnerId);
    }

    private static boolean hasRole(Authentication auth, String roleName) {
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        for (GrantedAuthority authority : auth.getAuthorities()) {
            if (roleName.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}
