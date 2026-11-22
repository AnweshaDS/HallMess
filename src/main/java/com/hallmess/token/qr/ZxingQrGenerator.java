package com.hallmess.token.qr;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Adapter that makes the ZXing library fit the QrGenerator interface. */
@Component
public class ZxingQrGenerator implements QrGenerator {

    @Override
    public byte[] generatePng(String content, int sizePixels) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("content is required");
        }
        if (sizePixels <= 0) {
            throw new IllegalArgumentException("sizePixels must be positive");
        }
        try {
            BitMatrix matrix = new QRCodeWriter()
                    .encode(content, BarcodeFormat.QR_CODE, sizePixels, sizePixels);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("Could not generate QR code", e);
        }
    }
}
