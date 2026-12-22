package com.kds.minibank.service;

import com.kds.minibank.dto.CashRequest;
import com.kds.minibank.dto.CashResponse;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** UC-06. Co y KHONG dat @Transactional: khi vuong UNIQUE phai doc lai ngoai transaction da bi huy. */
@Service
public class CashService {

    static final long MAX_AMOUNT = 1_000_000_000L;

    private final CurrentUserProvider currentUserProvider;
    private final CashExecutor cashExecutor;

    public CashService(CurrentUserProvider currentUserProvider, CashExecutor cashExecutor) {
        this.currentUserProvider = currentUserProvider;
        this.cashExecutor = cashExecutor;
    }

    public CashResponse deposit(long accountId, String idempotencyKey, CashRequest request) {
        long amount = request.amount();
        IdempotentRequest idempotent = IdempotentRequest.of(currentUserProvider.currentUserId(), idempotencyKey,
                TransactionType.DEPOSIT, accountId, amount, request.description());
        requireValidAmount(amount);

        Optional<CashResponse> previous = cashExecutor.findPrevious(idempotent);
        if (previous.isPresent()) {
            return previous.get();
        }
        try {
            return cashExecutor.deposit(accountId, amount, request.description(), idempotent);
        } catch (DataIntegrityViolationException e) {
            // Cung key nhung khac tai khoan thi hai yeu cau khong cho nhau o buoc khoa, UNIQUE chan o day
            return cashExecutor.findPreviousInNewTransaction(idempotent).orElseThrow(() -> e);
        }
    }

    /** BR-01. */
    private static void requireValidAmount(long amount) {
        if (amount <= 0 || amount > MAX_AMOUNT) {
            throw new BusinessException(ErrorCode.INVALID_AMOUNT, "So tien phai tu 1 den " + MAX_AMOUNT + " VND");
        }
    }
}
