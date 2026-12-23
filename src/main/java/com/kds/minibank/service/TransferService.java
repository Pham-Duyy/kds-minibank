package com.kds.minibank.service;

import com.kds.minibank.dto.TransferRequest;
import com.kds.minibank.dto.TransferResponse;
import com.kds.minibank.entity.Account;
import com.kds.minibank.entity.AppUser;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AppUserRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * UC-08. Co y KHONG dat @Transactional, vi hai ly do:
 * tai khoan doc o day (truoc khi khoa) khong duoc nam san trong persistence context cua TransferExecutor,
 * neu khong Hibernate co the dung lai so du cu; va khi vuong UNIQUE phai doc lai ngoai transaction da bi huy.
 */
@Service
public class TransferService {

    private final CurrentUserProvider currentUserProvider;
    private final AppUserRepository appUserRepository;
    private final AccountRepository accountRepository;
    private final TransferExecutor transferExecutor;

    public TransferService(CurrentUserProvider currentUserProvider, AppUserRepository appUserRepository,
            AccountRepository accountRepository, TransferExecutor transferExecutor) {
        this.currentUserProvider = currentUserProvider;
        this.appUserRepository = appUserRepository;
        this.accountRepository = accountRepository;
        this.transferExecutor = transferExecutor;
    }

    public TransferResponse transfer(String idempotencyKey, TransferRequest request) {
        long userId = currentUserProvider.currentUserId();
        long amount = request.amount();
        IdempotentRequest idempotent = IdempotentRequest.of(userId, idempotencyKey, TransactionType.TRANSFER,
                request.fromAccountId(), request.toAccountNumber(), amount, request.description());
        CashService.requireValidAmount(amount);

        Optional<TransferResponse> previous = transferExecutor.findPrevious(idempotent);
        if (previous.isPresent()) {
            return previous.get();
        }

        long sourceId = request.fromAccountId();
        requireOwnAccount(userId, sourceId);
        long destinationId = findDestination(request.toAccountNumber(), sourceId);
        try {
            return transferExecutor.transfer(sourceId, destinationId, amount, request.description(), idempotent);
        } catch (DataIntegrityViolationException e) {
            // Cung key nhung khac ca hai tai khoan thi hai yeu cau khong cho nhau o buoc khoa, UNIQUE chan o day
            return transferExecutor.findPreviousInNewTransaction(idempotent).orElseThrow(() -> e);
        }
    }

    /**
     * Khong ton tai va khong phai cua minh tra cung mot loi, de khong do duoc tai khoan nao ton tai.
     * Kiem tra truoc khi khoa duoc, vi chu tai khoan khong bao gio thay doi. Nhan vien khong co customerId
     * nen cung bi tu choi o day; Sprint 4 se chan som hon theo vai tro.
     */
    private void requireOwnAccount(long userId, long accountId) {
        Long customerId = appUserRepository.findById(userId).map(AppUser::getCustomerId).orElse(null);
        boolean own = customerId != null && accountRepository.findById(accountId)
                .filter(account -> account.getCustomerId() == customerId).isPresent();
        if (!own) {
            throw new BusinessException(ErrorCode.ACCOUNT_ACCESS_DENIED, "Khong co quyen voi tai khoan nay");
        }
    }

    private long findDestination(String accountNumber, long sourceId) {
        long destinationId = accountRepository.findByAccountNumber(accountNumber).map(Account::getId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DESTINATION_ACCOUNT_NOT_FOUND,
                        "Khong tim thay tai khoan dich"));
        // BR-04
        if (destinationId == sourceId) {
            throw new BusinessException(ErrorCode.SAME_ACCOUNT_TRANSFER,
                    "Tai khoan dich trung voi tai khoan nguon");
        }
        return destinationId;
    }
}
