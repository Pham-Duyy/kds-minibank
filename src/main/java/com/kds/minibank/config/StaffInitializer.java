package com.kds.minibank.config;

import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Tao ADMIN (moi moi truong) va TELLER (chi profile dev) luc khoi dong neu chua co (SRS muc 5.10). */
@Component
@EnableConfigurationProperties(StaffProperties.class)
public class StaffInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StaffInitializer.class);

    private final StaffProperties properties;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public StaffInitializer(StaffProperties properties, AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder, Environment environment) {
        this.properties = properties;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (environment.containsProperty(AdminPasswordResetRunner.OPTION)) {
            return; // Lenh cap lai mat khau khong duoc tu tao ADMIN moi
        }
        createIfMissing(UserRole.ADMIN, properties.admin());
        if (environment.acceptsProfiles(Profiles.of("dev"))) {
            createIfMissing(UserRole.TELLER, properties.teller());
        }
    }

    private void createIfMissing(UserRole role, StaffProperties.Login login) {
        if (appUserRepository.existsByRole(role)) {
            return;
        }
        if (login == null || !login.isConfigured()) {
            log.warn("Chua co tai khoan {}. Dat MINIBANK_{}_USERNAME va MINIBANK_{}_PASSWORD roi khoi dong lai.",
                    role, role, role);
            return;
        }
        AppUser user = appUserRepository.save(AppUser.forStaff(
                login.username().strip(), passwordEncoder.encode(login.password()), role));
        log.info("Da tao tai khoan {} voi id {}", role, user.getId());
    }
}
