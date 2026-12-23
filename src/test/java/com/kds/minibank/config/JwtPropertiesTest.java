package com.kds.minibank.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtPropertiesTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "                                        ", "chi-co-31-ky-tu-nen-van-qua-nga"})
    void missingOrShortSecret_stopsStartupWithoutRevealingIt(String secret) {
        assertThatThrownBy(() -> new JwtProperties(secret).key())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bien moi truong JWT_SECRET bat buoc va phai dai it nhat 32 byte");
    }

    @Test
    void secretOf32Bytes_isAcceptedAndNeverPrinted() {
        JwtProperties properties = new JwtProperties("x".repeat(32));

        assertThat(properties.key().getEncoded()).hasSize(32);
        assertThat(properties.toString()).doesNotContain("xxx");
    }
}
