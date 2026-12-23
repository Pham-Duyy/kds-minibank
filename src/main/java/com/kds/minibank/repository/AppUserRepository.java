package com.kds.minibank.repository;

import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.UserRole;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    boolean existsByRole(UserRole role);

    /** SELECT ... FOR UPDATE: giu ban ghi toi khi transaction ket thuc. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.id = :id")
    Optional<AppUser> findByIdForUpdate(long id);

    /** Nhu tren, tim theo khach hang. Moi khach co dung mot tai khoan dang nhap (UC-02). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.customerId = :customerId")
    Optional<AppUser> findByCustomerIdForUpdate(long customerId);

    /** Nhu tren, tim theo vai tro. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUser u WHERE u.role = :role ORDER BY u.id")
    List<AppUser> findByRoleForUpdate(UserRole role);
}
