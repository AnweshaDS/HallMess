package com.hallmess.config;

import com.hallmess.user.entity.Role;
import com.hallmess.user.entity.RoleName;
import com.hallmess.user.entity.User;
import com.hallmess.user.repository.RoleRepository;
import com.hallmess.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/** On every start: make sure the four roles exist and the first ADMIN (from env vars) exists. */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminProperties adminProperties;
    private final Clock clock;

    public DataSeeder(RoleRepository roleRepository, UserRepository userRepository,
                      PasswordEncoder passwordEncoder, AdminProperties adminProperties, Clock clock) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminProperties = adminProperties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (RoleName name : RoleName.values()) {
            if (roleRepository.findByName(name).isEmpty()) {
                roleRepository.save(new Role(name));
                log.info("Created role {}", name);
            }
        }

        String adminEmail = adminProperties.email().trim().toLowerCase(Locale.ROOT);
        if (!userRepository.existsByEmail(adminEmail)) {
            User admin = new User("Administrator", adminEmail,
                    passwordEncoder.encode(adminProperties.password()), LocalDateTime.now(clock));
            roleRepository.findByName(RoleName.ROLE_ADMIN).ifPresent(role -> admin.getRoles().add(role));
            userRepository.save(admin);
            log.info("Seeded first admin account {}", adminEmail);
        }
    }
}
