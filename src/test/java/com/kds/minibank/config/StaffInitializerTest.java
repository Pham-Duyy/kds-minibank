package com.kds.minibank.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.kds.minibank.TestcontainersConfiguration;
import com.kds.minibank.config.StaffProperties.Login;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import com.kds.minibank.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class StaffInitializerTest {

    private static final StaffProperties CONFIGURED =
            new StaffProperties(new Login("admin", "admin-secret-1"), new Login("teller", "teller-secret-1"));

    @Autowired
    AppUserRepository appUserRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void br19_dev_createsAdminAndTellerOnce() {
        start(CONFIGURED, "dev");
        start(CONFIGURED, "dev");

        assertThat(appUserRepository.count()).isEqualTo(2);
        AppUser admin = appUserRepository.findByUsername("admin").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.getCustomerId()).isNull();
        assertThat(admin.isMustChangePassword()).isTrue();
        assertThat(admin.getTempPasswordExpiresAt()).isNull();
        assertThat(passwordEncoder.matches("admin-secret-1", admin.getPasswordHash())).isTrue();
        assertThat(appUserRepository.findByUsername("teller").orElseThrow().getRole()).isEqualTo(UserRole.TELLER);
    }

    @Test
    void prod_createsOnlyAdmin() {
        start(CONFIGURED, "prod");

        assertThat(appUserRepository.existsByRole(UserRole.ADMIN)).isTrue();
        assertThat(appUserRepository.existsByRole(UserRole.TELLER)).isFalse();
    }

    @Test
    void missingConfiguration_doesNotFailAndCreatesNothing() {
        start(new StaffProperties(new Login("admin", ""), null), "dev");

        assertThat(appUserRepository.count()).isZero();
    }

    @Test
    void propertiesToString_doesNotExposePasswords() {
        assertThat(CONFIGURED.toString()).doesNotContain("secret");
    }

    private void start(StaffProperties properties, String profile) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profile);
        new StaffInitializer(properties, appUserRepository, passwordEncoder, environment).run(null);
    }
}
