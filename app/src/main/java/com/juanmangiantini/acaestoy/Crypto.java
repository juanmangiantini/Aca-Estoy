package com.juanmangiantini.acaestoy;

import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** El código de vinculación define el canal y la llave: nadie más puede leer ni escribir. */
final class Crypto {
    static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

    static String newCode() {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 9; i++) sb.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    static String clean(String s) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toUpperCase().toCharArray()) {
            if (ALPHABET.indexOf(ch) >= 0) sb.append(ch);
        }
        return sb.toString();
    }

    static String pretty(String code) {
        if (code == null || code.length() != 9) return code;
        return code.substring(0, 3) + "-" + code.substring(3, 6) + "-" + code.substring(6);
    }

    static byte[] sha(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static String topic(String code) {
        byte[] h = sha("acaestoy|topic|" + code);
        StringBuilder sb = new StringBuilder("ae_");
        for (int i = 0; i < 20; i++) sb.append(String.format("%02x", h[i] & 0xff));
        return sb.toString();
    }

    static String enc(String code, String plain) throws Exception {
        SecretKeySpec k = new SecretKeySpec(sha("acaestoy|key|" + code), "AES");
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, k, new GCMParameterSpec(128, iv));
        byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] all = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, all, 0, iv.length);
        System.arraycopy(ct, 0, all, iv.length, ct.length);
        return "AE1:" + Base64.encodeToString(all, Base64.NO_WRAP);
    }

    static String dec(String code, String s) {
        try {
            if (s == null || !s.startsWith("AE1:")) return null;
            byte[] all = Base64.decode(s.substring(4), Base64.NO_WRAP);
            SecretKeySpec k = new SecretKeySpec(sha("acaestoy|key|" + code), "AES");
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, all, 0, 12));
            byte[] pt = c.doFinal(all, 12, all.length - 12);
            return new String(pt, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
