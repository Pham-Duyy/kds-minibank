package com.kds.minibank.dto;

import java.time.LocalDate;
import java.util.List;

/** UC-20. daily xep tu ngay cu toi hom nay, du moi ngay ke ca ngay khong co giao dich. */
public record OverviewResponse(long customerCount, long totalBalance, AccountCounts accounts, List<Day> daily) {

    public record AccountCounts(long active, long locked, long closed) {
    }

    /** Ngay theo gio Viet Nam. */
    public record Day(LocalDate date, Total deposits, Total withdrawals, Total transfers) {
    }

    public record Total(long count, long amount) {

        public static final Total ZERO = new Total(0, 0);
    }
}
