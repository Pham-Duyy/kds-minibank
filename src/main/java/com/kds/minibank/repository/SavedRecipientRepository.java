package com.kds.minibank.repository;

import com.kds.minibank.entity.SavedRecipient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SavedRecipientRepository extends JpaRepository<SavedRecipient, Long> {

    boolean existsByCustomerIdAndAccountId(long customerId, long accountId);

    @Query(value = """
            SELECT r.id AS id, a.accountNumber AS accountNumber, c.fullName AS fullName, r.nickname AS nickname
            FROM SavedRecipient r JOIN Account a ON a.id = r.accountId JOIN Customer c ON c.id = a.customerId
            WHERE r.customerId = :customerId
            ORDER BY LOWER(r.nickname), r.id
            """,
            countQuery = "SELECT COUNT(r) FROM SavedRecipient r WHERE r.customerId = :customerId")
    Page<RecipientRow> findRecipients(long customerId, Pageable pageable);

    /** Tra so dong da xoa: 0 neu khong ton tai hoac thuoc danh ba cua khach khac. */
    @Modifying
    @Query("DELETE FROM SavedRecipient r WHERE r.id = :id AND r.customerId = :customerId")
    int deleteOwn(long id, long customerId);

    /** fullName la ten day du: phai che bang NameMasker truoc khi tra ra ngoai. */
    interface RecipientRow {

        long getId();

        String getAccountNumber();

        String getFullName();

        String getNickname();
    }
}
