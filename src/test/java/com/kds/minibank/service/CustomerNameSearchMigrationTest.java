package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.kds.minibank.TestcontainersConfiguration;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Migration V7: PostgreSQL va Java phai bo dau giong nhau, neu lech thi tim sot khach. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CustomerNameSearchMigrationTest {

    private static final String LETTERS = "aàáảãạăằắẳẵặâầấẩẫậbcdđeèéẻẽẹêềếểễệfghiìíỉĩịjklmn"
            + "oòóỏõọôồốổỗộơờớởỡợpqrstuùúủũụưừứửữựvwxyỳýỷỹỵz";

    @Autowired
    PostgreSQLContainer postgres;

    /** Nang cap tu ban 1.4.0 voi khach da co san: du lieu cu giu nguyen, ten duoc bo dau dung. */
    @Test
    void upgradeFillsSearchNameForExistingCustomers() {
        new JdbcTemplate(dataSource(postgres.getDatabaseName())).execute("CREATE DATABASE nang_cap_ten");
        DriverManagerDataSource old = dataSource("nang_cap_ten");
        Flyway.configure().dataSource(old).target("6").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(old);
        List<String> names = names();
        for (int i = 0; i < names.size(); i++) {
            jdbc.update("""
                    INSERT INTO customer (full_name, date_of_birth, id_number, email, phone, created_at)
                    VALUES (?, DATE '2000-01-01', ?, ?, '0900000001', TIMESTAMPTZ '2026-12-24 00:00:00Z')
                    """, names.get(i), "%012d".formatted(i), i + "@example.com");
        }
        String oldColumns = "SELECT id, full_name, date_of_birth, id_number, email, phone, created_at"
                + " FROM customer ORDER BY id";
        List<Map<String, Object>> before = jdbc.queryForList(oldColumns);

        Flyway.configure().dataSource(old).load().migrate();

        assertThat(jdbc.queryForList(oldColumns)).isEqualTo(before);
        assertThat(jdbc.queryForList("SELECT full_name_search FROM customer ORDER BY id", String.class))
                .isEqualTo(names.stream().map(SearchText::normalize).toList());
        jdbc.update("UPDATE customer SET full_name = 'Đỗ Ý' WHERE id = 1");
        assertThat(jdbc.queryForObject("SELECT full_name_search FROM customer WHERE id = 1", String.class))
                .isEqualTo("do y");
    }

    /** Moi chu cai tieng Viet, thuong va hoa, o ca hai dang Unicode, va vai ten that. */
    private static List<String> names() {
        List<String> names = new ArrayList<>(List.of("Nguyễn Văn An", "Đặng Hữu Đạt", "100% B_C", "Zoë O'Brien"));
        for (String letter : (LETTERS + LETTERS.toUpperCase(Locale.ROOT)).split("")) {
            names.add(letter);
            names.add(Normalizer.normalize(letter, Normalizer.Form.NFD));
        }
        return names;
    }

    private DriverManagerDataSource dataSource(String database) {
        return new DriverManagerDataSource(
                postgres.getJdbcUrl().replaceFirst("/" + postgres.getDatabaseName(), "/" + database),
                postgres.getUsername(), postgres.getPassword());
    }
}
