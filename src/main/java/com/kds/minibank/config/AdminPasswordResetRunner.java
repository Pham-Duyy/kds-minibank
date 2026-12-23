package com.kds.minibank.config;

import com.kds.minibank.MinibankApplication;
import com.kds.minibank.dto.ResetPasswordResponse;
import com.kds.minibank.service.PasswordService;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Lenh chay mot lan tren may chu khi ADMIN quen mat khau (SRS muc 5.10): cap mat khau tam, in ra man hinh roi
 * thoat. Khong co API tuong ung: ai chay duoc lenh nay thi von da vao duoc may chu.
 */
public final class AdminPasswordResetRunner {

    /** Dung tren dong lenh: --reset-admin-password. */
    public static final String OPTION = "reset-admin-password";

    private static final Logger log = LoggerFactory.getLogger(AdminPasswordResetRunner.class);

    private static final DateTimeFormatter EXPIRY =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private AdminPasswordResetRunner() {
    }

    public static boolean isRequested(String[] args) {
        return new DefaultApplicationArguments(args).containsOption(OPTION);
    }

    /** Tra ve ma thoat: 0 la thanh cong. */
    public static int run(String[] args) {
        // Cong -1: khong mo HTTP, nen chay duoc ben canh ung dung dang phuc vu
        String[] withoutHttp = Stream.concat(Stream.of(args), Stream.of("--server.port=-1")).toArray(String[]::new);
        ResetPasswordResponse reset;
        try (ConfigurableApplicationContext context =
                SpringApplication.run(MinibankApplication.class, withoutHttp)) {
            reset = context.getBean(PasswordService.class).resetAdmin();
        } catch (RuntimeException e) {
            log.error("Khong cap lai duoc mat khau ADMIN: {}", e.getMessage());
            return 1;
        }
        // In sau khi ung dung da tat, de mat khau nam cuoi man hinh
        print(reset);
        return 0;
    }

    /** In thang ra man hinh, khong qua log, de mat khau khong nam lai trong file log. */
    private static void print(ResetPasswordResponse reset) {
        System.out.printf("%nDa cap lai mat khau ADMIN. Mat khau nay chi hien mot lan.%n"
                        + "  Ten dang nhap: %s%n  Mat khau tam:  %s%n  Han dung:      %s (gio Viet Nam)%n"
                        + "Dang nhap roi doi mat khau bang POST /auth/change-password.%n%n",
                reset.username(), reset.temporaryPassword(), EXPIRY.format(reset.temporaryPasswordExpiresAt()));
    }
}
