package com.mediqueue.mediqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.mediqueue.mediqueue.exception.BadRequestException;

class QrCodeServiceTest {

    private static final String KEY = "unit-test-qr-signing-key-0123456789abcdef";
    private static final String OTHER_KEY = "another-qr-signing-key-fedcba9876543210";
    private static final String PNG_PREFIX = "data:image/png;base64,";

    private final QrCodeService service = new QrCodeService("", KEY);

    @Test
    void payloadIsDeterministicAndCarriesTokenIdSecretAndSignature() {
        String first = service.payloadFor(42L);
        String second = service.payloadFor(42L);

        assertThat(first).isEqualTo(second);
        String[] parts = first.split("\\.");
        assertThat(parts).hasSize(4);
        assertThat(parts[0]).isEqualTo("MQ1");
        assertThat(parts[1]).isEqualTo("42");
        assertThat(parts[2]).isEqualTo(service.secretFor(42L)).isNotBlank();
        assertThat(parts[3]).isNotBlank();
        assertThat(service.secretFor(42L)).isNotEqualTo(service.secretFor(43L));
        assertThat(service.parseAndVerify(first)).isEqualTo(42L);
    }

    @Test
    void parseAndVerifyRejectsTamperedPayloadFields() {
        String payload = service.payloadFor(7L);
        String[] parts = payload.split("\\.");

        String tamperedId = parts[0] + ".8." + parts[2] + "." + parts[3];
        String tamperedSecret = parts[0] + "." + parts[1] + "." + service.secretFor(8L) + "." + parts[3];
        char flipped = parts[3].charAt(0) == 'A' ? 'B' : 'A';
        String tamperedSignature = parts[0] + "." + parts[1] + "." + parts[2] + "."
                + flipped + parts[3].substring(1);

        for (String bad : new String[]{tamperedId, tamperedSecret, tamperedSignature}) {
            assertThatThrownBy(() -> service.parseAndVerify(bad))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage(QrCodeService.INVALID_QR_MESSAGE);
        }
    }

    @Test
    void parseAndVerifyRejectsMalformedInput() {
        String[] invalid = {null, "", "   ", "hello", "MQ1", "MQ1.1.2", "MQ1.abc.def.ghi",
                "MQ1.-1.secret.sig", "MQ1.0.secret.sig", "MQ1.1.secret.sig.extra", "XX1.1.secret.sig",
                "MQ1..secret.sig", "MQ1.1..sig", "MQ1.1.secret."};
        for (String bad : invalid) {
            assertThatThrownBy(() -> service.parseAndVerify(bad))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage(QrCodeService.INVALID_QR_MESSAGE);
        }
    }

    @Test
    void payloadsSignedWithAnotherKeyAreRejected() {
        QrCodeService other = new QrCodeService(OTHER_KEY, "ignored-fallback-key-0123456789abcdef");
        String forged = other.payloadFor(5L);

        assertThatThrownBy(() -> service.parseAndVerify(forged))
                .isInstanceOf(BadRequestException.class)
                .hasMessage(QrCodeService.INVALID_QR_MESSAGE);
    }

    @Test
    void explicitSigningKeyTakesPrecedenceOverJwtFallback() {
        QrCodeService explicit = new QrCodeService(KEY, OTHER_KEY);
        QrCodeService fallbackOnly = new QrCodeService("  ", OTHER_KEY);

        assertThat(explicit.payloadFor(1L)).isEqualTo(service.payloadFor(1L));
        assertThat(fallbackOnly.payloadFor(1L)).isNotEqualTo(service.payloadFor(1L));
        assertThat(fallbackOnly.parseAndVerify(fallbackOnly.payloadFor(1L))).isEqualTo(1L);
    }

    @Test
    void generatedPngDataUrlDecodesBackToTheSamePayload() throws Exception {
        String payload = service.payloadFor(12L);
        String dataUrl = service.toPngDataUrl(payload);

        assertThat(dataUrl).startsWith(PNG_PREFIX);
        byte[] png = Base64.getDecoder().decode(dataUrl.substring(PNG_PREFIX.length()));
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(320);
        assertThat(image.getHeight()).isEqualTo(320);

        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        RGBLuminanceSource source = new RGBLuminanceSource(image.getWidth(), image.getHeight(), pixels);
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
        String decoded = new MultiFormatReader()
                .decode(bitmap, Map.of(DecodeHintType.CHARACTER_SET, "UTF-8"))
                .getText();

        assertThat(decoded).isEqualTo(payload);
        assertThat(service.parseAndVerify(decoded)).isEqualTo(12L);
    }

    @Test
    void rejectsSigningKeysShorterThan32Characters() {
        assertThatThrownBy(() -> new QrCodeService("", "too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
        assertThatThrownBy(() -> new QrCodeService("   ", ""))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void formatsDailyTokenNumbers() {
        assertThat(QrCodeService.formatTokenNumber(1)).isEqualTo("T-001");
        assertThat(QrCodeService.formatTokenNumber(27)).isEqualTo("T-027");
        assertThat(QrCodeService.formatTokenNumber(1234)).isEqualTo("T-1234");
    }
}
