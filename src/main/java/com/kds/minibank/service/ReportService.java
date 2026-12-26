package com.kds.minibank.service;

import static com.kds.minibank.service.TransactionQueryService.BUSINESS_ZONE;

import com.kds.minibank.dto.OverviewResponse;
import com.kds.minibank.dto.OverviewResponse.AccountCounts;
import com.kds.minibank.dto.OverviewResponse.Day;
import com.kds.minibank.dto.OverviewResponse.Total;
import com.kds.minibank.entity.AccountStatus;
import com.kds.minibank.entity.TransactionType;
import com.kds.minibank.repository.AccountRepository;
import com.kds.minibank.repository.AccountRepository.StatusTotal;
import com.kds.minibank.repository.AccountTransactionRepository;
import com.kds.minibank.repository.AccountTransactionRepository.DailyTotal;
import com.kds.minibank.repository.CustomerRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** UC-20: so lieu tong quan. Cong tien trong database, khong tai tung giao dich ve. */
@Service
public class ReportService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final AccountTransactionRepository transactionRepository;
    private final Clock clock;

    public ReportService(CustomerRepository customerRepository, AccountRepository accountRepository,
            AccountTransactionRepository transactionRepository, Clock clock) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    /** days ngay gan nhat, tinh ca hom nay. REPEATABLE_READ: moi so lieu lay tai cung mot thoi diem. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public OverviewResponse overview(int days) {
        Map<AccountStatus, Long> counts = new EnumMap<>(AccountStatus.class);
        long totalBalance = 0;
        for (StatusTotal total : accountRepository.totalsByStatus()) {
            counts.put(total.getStatus(), total.getCount());
            totalBalance += total.getBalance();
        }
        AccountCounts accounts = new AccountCounts(counts.getOrDefault(AccountStatus.ACTIVE, 0L),
                counts.getOrDefault(AccountStatus.LOCKED, 0L), counts.getOrDefault(AccountStatus.CLOSED, 0L));
        return new OverviewResponse(customerRepository.count(), totalBalance, accounts, daily(days));
    }

    private List<Day> daily(int days) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), BUSINESS_ZONE);
        LocalDate first = today.minusDays(days - 1L);
        Map<LocalDate, Map<TransactionType, Total>> totals = new HashMap<>();
        for (DailyTotal row : transactionRepository.dailyTotals(BUSINESS_ZONE.getId(),
                first.atStartOfDay(BUSINESS_ZONE).toInstant(),
                today.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant())) {
            totals.computeIfAbsent(row.getDay(), day -> new EnumMap<>(TransactionType.class))
                    .put(TransactionType.valueOf(row.getType()), new Total(row.getCount(), row.getAmount()));
        }
        return first.datesUntil(today.plusDays(1)).map(date -> {
            Map<TransactionType, Total> day = totals.getOrDefault(date, Map.of());
            return new Day(date, day.getOrDefault(TransactionType.DEPOSIT, Total.ZERO),
                    day.getOrDefault(TransactionType.WITHDRAWAL, Total.ZERO),
                    day.getOrDefault(TransactionType.TRANSFER, Total.ZERO));
        }).toList();
    }
}
