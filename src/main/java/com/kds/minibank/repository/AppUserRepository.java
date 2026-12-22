package com.kds.minibank.repository;

import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    boolean existsByRole(UserRole role);
}
