package com.kds.minibank.service;

import com.kds.minibank.entity.AccountTransaction;
import com.kds.minibank.exception.BusinessException;
import com.kds.minibank.exception.ErrorCode;
import com.kds.minibank.repository.AccountTransactionRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class IdempotencyService {

    private final AccountTransactionRepository transactionRepository;

    public IdempotencyService(AccountTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    /** Giao dich da thanh cong voi key nay, neu co. Cung key nhung khac noi dung thi bao loi (BR-08). */
    public Optional<AccountTransaction> findPrevious(IdempotentRequest request) {
        Optional<AccountTransaction> previous =
                transactionRepository.findByCreatedByAndIdempotencyKey(request.userId(), request.key());
        if (previous.isPresent() && !previous.get().getRequestHash().equals(request.hash())) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED,
                    "Idempotency-Key da duoc dung cho mot yeu cau khac");
        }
        return previous;
    }
}
