package com.kds.minibank.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import java.util.Locale;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchTextTest {

    @ParameterizedTest
    @CsvSource({
        "àáảãạăằắẳẵặâầấẩẫậ, aaaaaaaaaaaaaaaaa",
        "èéẻẽẹêềếểễệ, eeeeeeeeeee",
        "ìíỉĩị, iiiii",
        "òóỏõọôồốổỗộơờớởỡợ, ooooooooooooooooo",
        "ùúủũụưừứửữự, uuuuuuuuuuu",
        "ỳýỷỹỵ, yyyyy",
        "đ, d",
        "Nguyễn Đặng Ước, nguyen dang uoc",
        "100% B_C-1, 100% b_c-1"})
    void removesVietnameseAccentsInEveryForm(String text, String expected) {
        String upper = text.toUpperCase(Locale.ROOT);

        assertThat(SearchText.normalize(text)).isEqualTo(expected);
        assertThat(SearchText.normalize(upper)).isEqualTo(expected);
        assertThat(SearchText.normalize(Normalizer.normalize(upper, Normalizer.Form.NFD))).isEqualTo(expected);
    }
}
