package org.master3307.kobyte;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.MediaStore;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Keeps the key of this device encrypted. The phone's key store holds what is needed to read it and never gives it away.
 */
@CapacitorPlugin(name = "Vault")
public class VaultPlugin extends Plugin {
    private static final String ALIAS = "kobyte";
    /**
     * The only address the key is sent to.
     */
    private static final String FILES = "https://kobyte.master3307.org/sync/files/";

    private SharedPreferences getStorage() {
        return getContext().getSharedPreferences("vault", Context.MODE_PRIVATE);
    }

    /**
     * The phone's own key, which is made the first time.
     */
    private SecretKey getKey() throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) {
            return (SecretKey) store.getKey(ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return generator.generateKey();
    }

    /**
     * @return the key to the account, or null if this phone isn't connected
     */
    private String readToken() throws GeneralSecurityException, IOException {
        String saved = getStorage().getString("token", null);
        if (saved == null) {
            return null;
        }
        String[] parts = saved.split(" ");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }

    /**
     * Gives the page the key to the account and the app's version.
     */
    @PluginMethod
    public void load(PluginCall call) {
        JSObject result = new JSObject();
        result.put("version", BuildConfig.VERSION_NAME);
        try {
            result.put("token", readToken());
        } catch (GeneralSecurityException | IOException | RuntimeException e) {
            // The phone's key is gone, for example after a repair. The person can connect again.
            getStorage().edit().clear().apply();
        }
        call.resolve(result);
    }

    /**
     * Encrypts the key and keeps it, together with the random start value that reading it needs.
     */
    @PluginMethod
    public void save(PluginCall call) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getKey());
            byte[] secret = cipher.doFinal(call.getString("token").getBytes(StandardCharsets.UTF_8));
            getStorage().edit().putString("token", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + " "
                + Base64.encodeToString(secret, Base64.NO_WRAP)).apply();
            call.resolve();
        } catch (GeneralSecurityException | IOException | RuntimeException e) {
            call.reject("The key could not be saved");
        }
    }

    /**
     * Forgets the key when the person disconnects.
     */
    @PluginMethod
    public void clear(PluginCall call) {
        getStorage().edit().clear().apply();
        call.resolve();
    }

    /**
     * Writes the parts of a file one after the other into Downloads.
     */
    @PluginMethod
    public void download(PluginCall call) {
        saveTo(call, out -> {
            for (Object url : call.getArray("urls").toList()) {
                fetch((String) url, out);
            }
        });
    }

    /**
     * Writes something that was made in the app into Downloads. It comes as Base64.
     */
    @PluginMethod
    public void write(PluginCall call) {
        saveTo(call, out -> out.write(Base64.decode(call.getString("data"), Base64.NO_WRAP)));
    }

    private interface Writer {
        void write(OutputStream out) throws Exception;
    }

    /**
     * Others only see the file once it is complete. A failure leaves nothing.
     */
    private void saveTo(PluginCall call, Writer writer) {
        execute(() -> {
            ContentResolver files = getContext().getContentResolver();
            Uri target = null;
            try {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, call.getString("name"));
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                target = files.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                try (OutputStream out = files.openOutputStream(target)) {
                    writer.write(out);
                }
                values.clear();
                values.put(MediaStore.Downloads.IS_PENDING, 0);
                files.update(target, values, null, null);
                call.resolve();
            } catch (Exception e) {
                if (target != null) {
                    files.delete(target, null, null);
                }
                call.reject("The download failed");
            }
        });
    }

    /**
     * Adds one part to the file.
     */
    private void fetch(String url, OutputStream out) throws GeneralSecurityException, IOException {
        // the key only ever goes to our own server
        if (!url.startsWith(FILES) && !BuildConfig.DEBUG) {
            throw new IOException("Not our server");
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(60_000);
            connection.setRequestProperty("Authorization", "Bearer " + readToken());
            if (connection.getResponseCode() != 200) {
                throw new IOException("The server answered " + connection.getResponseCode());
            }
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[65_536];
                for (int length; (length = in.read(buffer)) != -1;) {
                    out.write(buffer, 0, length);
                }
            }
        } finally {
            connection.disconnect();
        }
    }
}
