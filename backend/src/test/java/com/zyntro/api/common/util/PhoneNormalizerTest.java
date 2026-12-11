package com.zyntro.api.common.util;

import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhoneNormalizerTest {

    @Test
    void normalizesEgyptianLocalNumbersAndFormatting() {
        assertThat(PhoneNormalizer.normalizeRequired("0101 234 5678")).isEqualTo("+201012345678");
        assertThat(PhoneNormalizer.normalizeRequired("011-2345-6789")).isEqualTo("+201123456789");
        assertThat(PhoneNormalizer.normalizeRequired("0020 120 555 4433")).isEqualTo("+201205554433");
        assertThat(PhoneNormalizer.normalizeRequired(" +1 (415) 555-2671 ")).isEqualTo("+14155552671");
    }

    @Test
    void normalizeOptionalReturnsNullOnBlank() {
        assertThat(PhoneNormalizer.normalizeOptional(null)).isNull();
        assertThat(PhoneNormalizer.normalizeOptional("   ")).isNull();
        assertThat(PhoneNormalizer.normalizeOptional("01001234567")).isEqualTo("+201001234567");
    }

    @Test
    void invalidPhoneThrowsBadRequest() {
        assertThatThrownBy(() -> PhoneNormalizer.normalizeRequired("abc-123"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_PHONE_FORMAT", HttpStatus.BAD_REQUEST);

        assertThatThrownBy(() -> PhoneNormalizer.normalizeRequired(""))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_PHONE_FORMAT", HttpStatus.BAD_REQUEST);
    }

    @Test
    void masksPhoneSafely() {
        assertThat(PhoneNormalizer.mask("+201012345678")).isEqualTo("+201****5678");
        assertThat(PhoneNormalizer.mask("1234")).isEqualTo("***");
    }
}
