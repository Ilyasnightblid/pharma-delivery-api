package com.ilyas.pharma.order;

import java.util.Optional;

/** The type is read from the file signature, never trusted from the client. */
final class FileTypes {
    private FileTypes() {}

    static Optional<String> detect(byte[] d) {
        if (startsWith(d, '%', 'P', 'D', 'F')) return Optional.of("application/pdf");
        if (startsWith(d, 0x89, 'P', 'N', 'G')) return Optional.of("image/png");
        if (startsWith(d, 0xFF, 0xD8, 0xFF)) return Optional.of("image/jpeg");
        return Optional.empty();
    }

    private static boolean startsWith(byte[] data, int... signature) {
        if (data.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((data[i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }
}
