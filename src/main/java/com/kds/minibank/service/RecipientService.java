package com.kds.minibank.service;

import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.dto.RecipientLookupResponse;
import com.kds.minibank.dto.RecipientResponse;
import com.kds.minibank.dto.SaveRecipientRequest;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.SavedRecipient;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.CustomerRepository;
import com.kds.minibank.repository.SavedRecipientRepository;
import java.time.Clock;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tra ten nguoi nhan (UC-22) va danh ba nguoi nhan (UC-23) cua khach dang dang nhap. */
@Service
public class RecipientService {

    private final AccountAccessGuard accountAccessGuard;
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final SavedRecipientRepository recipientRepository;
    private final Clock clock;

    public RecipientService(AccountAccessGuard accountAccessGuard, AccountRepository accountRepository,
            CustomerRepository customerRepository, SavedRecipientRepository recipientRepository, Clock clock) {
        this.accountAccessGuard = accountAccessGuard;
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.recipientRepository = recipientRepository;
        this.clock = clock;
    }

    /** Tai khoan bi khoa hay da dong van tra ten nhu binh thuong, de khong lo trang thai. */
    @Transactional(readOnly = true)
    public RecipientLookupResponse lookup(String accountNumber) {
        Account account = findAccount(accountNumber);
        return new RecipientLookupResponse(account.getAccountNumber(), maskedOwner(account));
    }

    @Transactional(readOnly = true)
    public PageResponse<RecipientResponse> list(int page, int size) {
        return PageResponse.from(recipientRepository.findRecipients(currentCustomer(), PageRequest.of(page, size)),
                row -> new RecipientResponse(row.getId(), row.getAccountNumber(),
                        NameMasker.mask(row.getFullName()), row.getNickname()));
    }

    /** Hai yeu cau trung den cung luc thi UNIQUE chan yeu cau sau, GlobalExceptionHandler doi thanh cung ma 409. */
    @Transactional
    public RecipientResponse save(SaveRecipientRequest request) {
        long customerId = currentCustomer();
        Account account = findAccount(request.accountNumber());
        if (recipientRepository.existsByCustomerIdAndAccountId(customerId, account.getId())) {
            throw new BusinessException(ErrorCode.RECIPIENT_EXISTS, "Tai khoan nay da co trong danh ba");
        }
        SavedRecipient saved = recipientRepository.save(
                new SavedRecipient(customerId, account.getId(), request.nickname(), clock.instant()));
        return new RecipientResponse(saved.getId(), account.getAccountNumber(), maskedOwner(account),
                saved.getNickname());
    }

    /** Khong ton tai va thuoc danh ba cua khach khac tra cung mot loi. */
    @Transactional
    public void delete(long recipientId) {
        if (recipientRepository.deleteOwn(recipientId, currentCustomer()) == 0) {
            throw new BusinessException(ErrorCode.RECIPIENT_NOT_FOUND, "Khong tim thay nguoi nhan");
        }
    }

    /** Nhan vien da bi SecurityConfig chan theo vai tro; neu lot toi day van bi tu choi. */
    private long currentCustomer() {
        return accountAccessGuard.restrictedToCustomer().orElseThrow(AccountAccessGuard::denied);
    }

    private Account findAccount(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new BusinessException(ErrorCode.DESTINATION_ACCOUNT_NOT_FOUND,
                        "Khong tim thay tai khoan nhan"));
    }

    private String maskedOwner(Account account) {
        return NameMasker.mask(customerRepository.findById(account.getCustomerId()).orElseThrow().getFullName());
    }
}
