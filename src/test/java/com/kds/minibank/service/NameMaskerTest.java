package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NameMaskerTest {

    @ParameterizedTest
    @CsvSource({
            "Nguyễn Văn An,             N. V. An",
            "Lê An,                     L. An",
            "An,                        An",
            "Công Tằng Tôn Nữ Thị Ánh,  C. T. T. N. T. Ánh",
            "đặng ông ích,              Đ. Ô. ích",
            "'  Nguyễn   Văn  An  ',    N. V. An"})
    void onlyTheLastWordIsKept(String fullName, String masked) {
        assertThat(NameMasker.mask(fullName)).isEqualTo(masked);
    }

    /** Ten go tu may Mac thuong la Unicode to hop: chu cai va dau la hai ky tu rieng. */
    @Test
    void combiningAccentsStayOnTheirLetter() {
        String decomposed = Normalizer.normalize("Ông Ích Ánh", Normalizer.Form.NFD);

        assertThat(NameMasker.mask(decomposed)).isEqualTo("Ô. Í. Ánh");
    }
}
