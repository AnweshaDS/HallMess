package com.hallmess.token.qr;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ZxingQrGeneratorTest {

    private final QrGenerator generator = new ZxingQrGenerator();

    @Test
    void generatePng_returnsBytesWithPngSignature() {
        byte[] png = generator.generatePng("abc123", 200);

        assertThat(png).isNotEmpty();
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 'P');
        assertThat(png[2]).isEqualTo((byte) 'N');
        assertThat(png[3]).isEqualTo((byte) 'G');
    }

    @Test
    void generatePng_rejectsBlankContent() {
        assertThatThrownBy(() -> generator.generatePng("   ", 200))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generatePng_rejectsNonPositiveSize() {
        assertThatThrownBy(() -> generator.generatePng("abc123", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
