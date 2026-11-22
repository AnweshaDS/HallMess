package com.hallmess.token.qr;

/**
 * Target interface of the Adapter pattern. The rest of the application depends on
 * this interface only, never on a specific QR library.
 */
public interface QrGenerator {

    /** Renders the content as a square QR code and returns it as PNG bytes. */
    byte[] generatePng(String content, int sizePixels);
}
