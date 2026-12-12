package id.jeda.kebun;

import android.content.Context;
import android.util.Base64;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Only server-signed entitlements unlock release builds. Debug access is explicit. */
public final class EntitlementClient {
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();
    public interface Callback { void done(boolean active, String message); }
    public static boolean configured() {
        return BuildConfig.VERIFIER_URL.startsWith("https://") && !BuildConfig.VERIFIER_PUBLIC_KEY.isBlank();
    }
    public static boolean active(Context c) {
        
        var p = c.getSharedPreferences("themeBilling", 0);
        return verify(p.getString("entitlement", ""), p.getString("purchaseToken", ""));
    }
    static boolean verify(String envelope, String token) {
        try {
            if (!configured() || token.isEmpty()) return false;
            JSONObject wrapper = new JSONObject(envelope);
            String encoded = wrapper.getString("payload");
            byte[] key = Base64.decode(BuildConfig.VERIFIER_PUBLIC_KEY, Base64.DEFAULT);
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(key)));
            sig.update(encoded.getBytes(StandardCharsets.US_ASCII));
            if (!sig.verify(Base64.decode(wrapper.getString("signature"), Base64.URL_SAFE | Base64.NO_WRAP))) return false;
            JSONObject value = new JSONObject(new String(Base64.decode(encoded, Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8));
            long now = System.currentTimeMillis();
            return value.getBoolean("active") && value.getString("packageName").equals(BuildConfig.APPLICATION_ID)
                && value.getString("productId").equals("jeda_tema") && value.getString("tokenHash").equals(hash(token))
                && value.getLong("issuedAt") <= now + 300000 && value.getLong("validUntil") > now
                && value.getLong("expiresAt") > now && value.getLong("validUntil") <= value.getLong("issuedAt") + 86400000L;
        } catch (Exception ignored) { return false; }
    }
    public static String hash(String value) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) s.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
        return s.toString();
    }
    public static void refreshSaved(Context c) {
        var p = c.getSharedPreferences("themeBilling", 0);
        String token = p.getString("purchaseToken", "");
        if (!token.isBlank() && System.currentTimeMillis() - p.getLong("lastVerify", 0) > 6 * 3600000L) verifyPurchase(c, token, (ok, message) -> {});
    }
    public static void verifyPurchase(Context context, String token, Callback callback) {
        Context c = context.getApplicationContext();
        IO.execute(() -> {
            HttpURLConnection connection = null;
            var p = c.getSharedPreferences("themeBilling", 0);
            try {
                if (!configured()) { callback.done(false, "Layanan langganan belum dikonfigurasi. Belum ada pembayaran."); return; }
                connection = (HttpURLConnection) URI.create(BuildConfig.VERIFIER_URL + "/v1/play/verify").toURL().openConnection();
                connection.setConnectTimeout(15000); connection.setReadTimeout(20000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("POST"); connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                byte[] body = new JSONObject().put("purchaseToken", token).toString().getBytes(StandardCharsets.UTF_8);
                try (var out = connection.getOutputStream()) { out.write(body); }
                int code = connection.getResponseCode();
                if (code == 403 || code == 404) {
                    p.edit().remove("entitlement").putLong("lastVerify", System.currentTimeMillis()).apply();
                    callback.done(false, "Langganan belum aktif atau sudah berakhir."); return;
                }
                if (code != 200) throw new IllegalStateException("Verification unavailable");
                String response;
                try (var in = connection.getInputStream(); var out = new java.io.ByteArrayOutputStream()) {
                    byte[] buffer = new byte[2048]; int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (out.size() + read > 20000) throw new SecurityException("Oversized entitlement");
                        out.write(buffer, 0, read);
                    }
                    response = out.toString(StandardCharsets.UTF_8.name());
                }
                if (!verify(response, token)) throw new SecurityException("Invalid entitlement");
                if(!token.equals(p.getString("purchaseToken",""))) {callback.done(false,"Akun pembelian berubah.");return;}
                JSONObject envelope = new JSONObject(response);
                long until = new JSONObject(new String(Base64.decode(envelope.getString("payload"), Base64.URL_SAFE), StandardCharsets.UTF_8)).getLong("validUntil");
                p.edit().putLong("themeUntil",until).putString("entitlement", response).putString("purchaseToken", token).putLong("lastVerify", System.currentTimeMillis()).apply();
                callback.done(true, "Tema Jeda aktif. Terima kasih sudah menjaga waktumu.");
            } catch (Exception ignored) { callback.done(false, "Verifikasi belum selesai. Periksa internet, lalu pulihkan pembelian. Pembelian tidak diulang."); }
            finally { if (connection != null) connection.disconnect(); }
        });
    }
    private EntitlementClient() {}
}
