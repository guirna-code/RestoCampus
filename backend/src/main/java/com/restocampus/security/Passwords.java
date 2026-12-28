package com.restocampus.security;

import com.restocampus.exception.ValidationException;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

public final class Passwords {
    private static final int ITERATIONS = 600_000;
    private static final String PREFIX = "pbkdf2-sha256$" + ITERATIONS + "$";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {}

    public static String hash(String value) {
        if (value == null || value.length() < 12 || value.length() > 128 || value.isBlank())
            throw new ValidationException("Mot de passe de 12 à 128 caractères requis");
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        var encoder = Base64.getEncoder();
        return PREFIX + encoder.encodeToString(salt) + "$" + encoder.encodeToString(derive(value, salt));
    }

    public static boolean verify(String value, String stored) {
        if (value == null || value.length() > 128) return false;
        if (stored == null) {
            // Missing accounts pay the same key derivation cost as an incorrect password.
            derive(value, new byte[16]);
            return false;
        }
        if (!stored.startsWith(PREFIX)) return false;
        String[] parts = stored.substring(PREFIX.length()).split("[$]", -1);
        if (parts.length != 2) return false;
        try {
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] expected = Base64.getDecoder().decode(parts[1]);
            return salt.length == 16 && expected.length == 32
                    && MessageDigest.isEqual(expected, derive(value, salt));
        } catch (IllegalArgumentException malformedEncoding) {
            return false;
        }
    }

    private static byte[] derive(String value, byte[] salt) {
        char[] chars = value.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, ITERATIONS, 256);
        Arrays.fill(chars, '\0');
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("PBKDF2 unavailable", failure);
        } finally {
            spec.clearPassword();
        }
    }
}
