package com.kds.minibank.service;

import com.kds.minibank.dto.AccountResponse;
import com.kds.minibank.dto.ChangeAccountStatusRequest;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.AccountStatusLog;
import com.kds.minibank.exception.AccountNotFoundException;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountStatusLogRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-11, UC-12: khoa, mo khoa, dong tai khoan. */
@Service
public class AccountStatusService {

    private final AccountRepository accountRepository;
    private final AccountStatusLogRepository statusLogRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public AccountStatusService(AccountRepository accountRepository,
            AccountStatusLogRepository statusLogRepository, CurrentUserProvider currentUserProvider, Clock clock) {
        this.accountRepository = accountRepository;
        this.statusLogRepository = statusLogRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Transactional
    public AccountResponse change(long accountId, ChangeAccountStatusRequest request) {
        long changedBy = currentUserProvider.currentUserId();
        AccountStatus next = AccountStatus.valueOf(request.status());

        // BR-16: khoa truoc, moi kiem tra trang thai va so du
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        AccountStatus previous = account.getStatus();
        if (!previous.canChangeTo(next)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Khong the chuyen trang thai tu " + previous + " sang " + next);
        }
        // BR-14. Khong ghi so du vao thong bao loi
        if (next == AccountStatus.CLOSED && account.getBalance() != 0) {
            throw new BusinessException(ErrorCode.ACCOUNT_BALANCE_NOT_ZERO, "Chi dong duoc tai khoan het tien");
        }

        account.changeStatus(next);
        // BR-13: cung transaction, nen khong the doi trang thai ma thieu nhat ky
        statusLogRepository.save(new AccountStatusLog(accountId, previous, next, request.reason().strip(),
                changedBy, clock.instant().truncatedTo(ChronoUnit.MICROS)));
        return AccountResponse.from(account);
    }
}
