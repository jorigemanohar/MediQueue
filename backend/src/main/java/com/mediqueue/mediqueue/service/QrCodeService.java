package com.mediqueue.mediqueue.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.mediqueue.mediqueue.exception.BadRequestException;

/**
 * Generates and verifies signed digital-token payloads and renders them as QR PNGs.
 *
 * <p>The payload is {@code MQ1.<tokenId>.<secret>.<signature>} where the secret and signature are
 * HMAC-SHA256 values keyed from the server's QR signing key (QR_SIGNING_KEY, falling back to
 * JWT_SECRET). Nothing secret is stored in the database, so a leaked row cannot be turned into a
 * valid QR code, and any tampering with the token id or secret fails signature verification.</p>
 */
@Service
public class QrCodeService {

    public static final String PAYLOAD_PREFIX = "MQ1";
    public static final String INVALID_QR_MESSAGE = "This QR code is not valid for MediQueue.";

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int MIN_KEY_LENGTH = 32;
    private static final int QR_SIZE_PX = 320;
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final SecretKeySpec codeKey;
    private final SecretKeySpec signatureKey;

    public QrCodeService(@Value("${app.qr.signing-key:}") String explicitKey,
                         @Value("${app.jwt.secret:}") String fallbackSecret) {
        String base = explicitKey != null && !explicitKey.isBlank()
                ? explicitKey.trim()
                : (fallbackSecret == null ? "" : fallbackSecret.trim());
        if (base.length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException(
                    "QR signing key is not configured. Set QR_SIGNING_KEY or JWT_SECRET to at least 32 characters.");
        }
        byte[] root = hmac(base.getBytes(StandardCharsets.UTF_8), "mediqueue-qr-root-v1");
        this.codeKey = new SecretKeySpec(hmac(root, "token-code-secret"), HMAC_ALGORITHM);
        this.signatureKey = new SecretKeySpec(hmac(root, "token-payload-signature"), HMAC_ALGORITHM);
    }

    /** Deterministic per-token secret derived from the server key and the token id. */
    public String secretFor(Long tokenId) {
        return URL_ENCODER.encodeToString(hmac(codeKey.getEncoded(), "token:" + tokenId));
    }

    /** Builds the signed payload that is encoded into the token's QR image. */
    public String payloadFor(Long tokenId) {
        String body = PAYLOAD_PREFIX + "." + tokenId + "." + secretFor(tokenId);
        String signature = URL_ENCODER.encodeToString(hmac(signatureKey.getEncoded(), body));
        return body + "." + signature;
    }

    /**
     * Verifies format, signature and secret consistency of a scanned QR payload.
     *
     * @return the token id carried by the payload
     * @throws BadRequestException when the payload is malformed or has been tampered with
     */
    public Long parseAndVerify(String payload) {
        if (payload == null) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }
        String trimmed = payload.trim();
        String[] parts = trimmed.split("\\.", -1);
        if (parts.length != 4 || !PAYLOAD_PREFIX.equals(parts[0])) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }
        String idPart = parts[1];
        if (idPart.isEmpty() || idPart.length() > 18 || !idPart.chars().allMatch(Character::isDigit)) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }
        long tokenId;
        try {
            tokenId = Long.parseLong(idPart);
        } catch (NumberFormatException ex) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }
        if (tokenId <= 0 || parts[2].isEmpty() || parts[3].isEmpty()) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }

        String body = parts[0] + "." + parts[1] + "." + parts[2];
        String expectedSignature = URL_ENCODER.encodeToString(hmac(signatureKey.getEncoded(), body));
        if (!constantTimeEquals(expectedSignature, parts[3])) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }
        if (!constantTimeEquals(secretFor(tokenId), parts[2])) {
            throw new BadRequestException(INVALID_QR_MESSAGE);
        }
        return tokenId;
    }

    /** Renders the payload as a QR code PNG wrapped in a data URL. */
    public String toPngDataUrl(String payload) {
        try {
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.MARGIN, 1,
                    EncodeHintType.CHARACTER_SET, "UTF-8");
            BitMatrix matrix = new QRCodeWriter().encode(
                    payload, BarcodeFormat.QR_CODE, QR_SIZE_PX, QR_SIZE_PX, hints);
            BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate the QR code image.", ex);
        }
    }

    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] hmac(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to compute the QR " + HMAC_ALGORITHM + " digest.", ex);
        }
    }

    public static String formatTokenNumber(int sequence) {
        return String.format(Locale.ROOT, "T-%03d", sequence);
    }
}
