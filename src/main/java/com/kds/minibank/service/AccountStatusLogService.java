package com.kds.minibank.service;

import com.kds.minibank.dto.AccountStatusLogResponse;
import com.kds.minibank.dto.PageResponse;
import com.kds.minibank.repository.AccountStatusLogRepository;
import java.time.YearMonth;
import java.util.function.Function;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-21: xem nhat ky khoa, mo khoa, dong tai khoan (BR-13). Ghi nhat ky la viec cua AccountStatusService. */
@Service
@Transactional(readOnly = true)
public class AccountStatusLogService {

    private final AccountStatusLogRepository logRepository;

    public AccountStatusLogService(AccountStatusLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    /** month = null: toan bo nhat ky. */
    public PageResponse<AccountStatusLogResponse> list(YearMonth month, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return PageResponse.from(month == null
                ? logRepository.findLogs(pageable)
                : logRepository.findLogsBetween(TransactionQueryService.startOf(month),
                        TransactionQueryService.startOf(month.plusMonths(1)), pageable), Function.identity());
    }
}
