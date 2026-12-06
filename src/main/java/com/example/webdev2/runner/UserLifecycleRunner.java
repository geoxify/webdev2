package com.example.webdev2.runner;

import com.example.webdev2.model.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Startup runner that demonstrates JPA entity lifecycle states:
 * Transient -> Managed -> Detached (without merging back).
 * Disabled by default for the Veterinary Clinic schema; enable with {@code app.lab-demos.enabled=true}.
 */
@Component
@ConditionalOnProperty(name = "app.lab-demos.enabled", havingValue = "true", matchIfMissing = false)
public class UserLifecycleRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserLifecycleRunner.class);

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(String... args) {
        Long existingCount = entityManager
                .createQuery("SELECT COUNT(u) FROM User u WHERE u.username = :username", Long.class)
                .setParameter("username", "jdoe")
                .getSingleResult();
        if (existingCount > 0) {
            return;
        }

        // 1. Create a new User instance (Transient)
        User user = new User("jdoe", "jdoe@example.com", LocalDateTime.now());
        log.info("1. [Transient] Created user: {}, managed={}", user, entityManager.contains(user));

        // 2. Persist the user (Managed)
        entityManager.persist(user);
        entityManager.flush();
        log.info("2. [Managed] Persisted user: {}, managed={}", user, entityManager.contains(user));

        // 3. Detach the user using entityManager.detach()
        entityManager.detach(user);
        log.info("3. [Detached] Detached user: {}, managed={}", user, entityManager.contains(user));

        // 4. Modify the user's email while detached
        user.setEmail("detached-updated@example.com");
        log.info("4. [Detached Modified] Updated in-memory email to: {}", user.getEmail());

        // 5. Do NOT merge it back; transaction commit will not persist the detached change.
        log.info("5. [Not Merged] Skipping merge(); database will retain the original email.");
    }
}
