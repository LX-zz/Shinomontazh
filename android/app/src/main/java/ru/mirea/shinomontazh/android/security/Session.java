package ru.mirea.shinomontazh.android.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class Session {

    private static final String ALIAS = "shinomontazh_refresh_key";
    private final SharedPreferences prefs;
    private volatile String accessToken;

    public Session(Context context) {
        prefs = context.getSharedPreferences(
                "secure_session", Context.MODE_PRIVATE);
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);

        if (store.containsAlias(ALIAS)) {
            return (SecretKey) store.getKey(ALIAS, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");

        generator.init(new KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT |
                KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                        KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());

        return generator.generateKey();
    }

    public String access() {
        return accessToken;
    }

    public synchronized void save(String access, String refresh)
            throws Exception {

        if (access == null || refresh == null ||
                access.isEmpty() || refresh.isEmpty()) {
            throw new IllegalStateException("Backend did not return tokens");
        }

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());

        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(
                refresh.getBytes(StandardCharsets.UTF_8));

        byte[] data = new byte[iv.length + encrypted.length];

        System.arraycopy(iv, 0, data, 0, iv.length);
        System.arraycopy(encrypted, 0, data, iv.length, encrypted.length);

        boolean saved = prefs.edit()
                .putString("refresh", Base64.encodeToString(data, Base64.NO_WRAP))
                .commit();

        if (!saved) {
            throw new IllegalStateException("Cannot save session");
        }

        accessToken = access;
    }

    public synchronized String refresh() {
        String value = prefs.getString("refresh", null);

        if (value == null) return null;

        try {
            byte[] data = Base64.decode(value, Base64.NO_WRAP);
            byte[] iv = Arrays.copyOfRange(data, 0, 12);
            byte[] encrypted = Arrays.copyOfRange(data, 12, data.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(),
                    new GCMParameterSpec(128, iv));

            return new String(
                    cipher.doFinal(encrypted), StandardCharsets.UTF_8);

        } catch (Exception e) {
            clear();
            return null;
        }
    }

    public synchronized void clear() {
        accessToken = null;
        prefs.edit().remove("refresh").commit();
    }
}
