package com.example.webdev2.runner;

import com.example.webdev2.model.ClinicUser;
import com.example.webdev2.model.Owner;
import com.example.webdev2.repository.ClinicUserRepository;
import com.example.webdev2.repository.OwnerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Opt-in local provisioning runner that hashes configured demo passwords with
 * {@link PasswordEncoder} (BCrypt) when {@code app.seed.users.enabled=true}.
 * Passwords come exclusively from environment variables or gitignored local properties;
 * raw passwords are never hardcoded or logged.
 */
@Component
@ConditionalOnProperty(name = "app.seed.users.enabled", havingValue = "true", matchIfMissing = false)
public class ClinicUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ClinicUserSeeder.class);

    private final ClinicUserRepository clinicUserRepository;
    private final OwnerRepository ownerRepository;
    private final PasswordEncoder passwordEncoder;

    private final String managerPassword;
    private final String readerPassword;
    private final String ownerPassword;

    public ClinicUserSeeder(ClinicUserRepository clinicUserRepository,
                            OwnerRepository ownerRepository,
                            PasswordEncoder passwordEncoder,
                            @Value("${app.seed.users.manager-password:}") String managerPassword,
                            @Value("${app.seed.users.reader-password:}") String readerPassword,
                            @Value("${app.seed.users.owner-password:}") String ownerPassword) {
        this.clinicUserRepository = clinicUserRepository;
        this.ownerRepository = ownerRepository;
        this.passwordEncoder = passwordEncoder;
        this.managerPassword = managerPassword;
        this.readerPassword = readerPassword;
        this.ownerPassword = ownerPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        provisionIfMissing("clinic_manager", managerPassword, "Clinic Manager (Staff)", "ROLE_MANAGER", null);
        provisionIfMissing("clinic_reader", readerPassword, "Clinic Viewer (Read-Only)", "ROLE_READER", null);

        List<Owner> owners = ownerRepository.findAllByOrderByIdAsc();
        Long linkedOwnerId = owners.isEmpty() ? null : owners.get(0).getId();
        if (linkedOwnerId != null) {
            provisionIfMissing("owner_carlos", ownerPassword, "Carlos Mendoza (Owner Portal)", "ROLE_OWNER", linkedOwnerId);
        }
    }

    private void provisionIfMissing(String username,
                                    String rawPassword,
                                    String displayName,
                                    String role,
                                    Long ownerId) {
        if (rawPassword == null || rawPassword.isBlank()) {
            log.debug("Skipping local seed for user '{}' because no password was configured.", username);
            return;
        }
        if (clinicUserRepository.existsByUsernameIgnoreCase(username)) {
            return;
        }
        ClinicUser user = new ClinicUser(
                username,
                passwordEncoder.encode(rawPassword),
                displayName,
                role,
                ownerId,
                true
        );
        clinicUserRepository.save(user);
        log.info("Provisioned local BCrypt-hashed account '{}' with role {}.", username, role);
    }
}
