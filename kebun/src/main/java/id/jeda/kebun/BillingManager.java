package id.jeda.kebun;

import android.app.Activity;
import com.android.billingclient.api.*;
import java.util.*;

public final class BillingManager implements PurchasesUpdatedListener {
    public interface Listener { void changed(); void message(String text); }
    private final Activity activity;
    private final Listener listener;
    private final BillingClient client;
    private ProductDetails details;
    private boolean connecting;
    public BillingManager(Activity activity, Listener listener) {
        this.activity = activity; this.listener = listener;
        client = BillingClient.newBuilder(activity).setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection().build();
    }
    private void ui(Runnable r) { activity.runOnUiThread(() -> { if (!activity.isFinishing() && !activity.isDestroyed()) r.run(); }); }
    public void connect() {
        if (client.isReady()) { load(); restore(false); return; }
        if (connecting) return;
        connecting = true;
        client.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult result) {
                connecting = false;
                if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) { load(); restore(false); }
                else ui(listener::changed);
            }
            @Override public void onBillingServiceDisconnected() { connecting = false; }
        });
    }
    private void load() {
        var product = QueryProductDetailsParams.Product.newBuilder().setProductId("jeda_tema").setProductType(BillingClient.ProductType.SUBS).build();
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(List.of(product)).build(), (result, products) -> {
            if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                details = products.getProductDetailsList().isEmpty() ? null : products.getProductDetailsList().get(0);
            }
            ui(listener::changed);
        });
    }
    private ProductDetails.SubscriptionOfferDetails offer(String plan) {
        if (details == null || details.getSubscriptionOfferDetails() == null) return null;
        for (var o : details.getSubscriptionOfferDetails()) if (o.getBasePlanId().equals(plan) && o.getOfferId() == null) return o;
        return null;
    }
    public String price(String plan) {
        var o = offer(plan);
        if (o == null) return null;
        var phases = o.getPricingPhases().getPricingPhaseList();
        return phases.isEmpty() ? null : phases.get(phases.size() - 1).getFormattedPrice();
    }
    public boolean ready(String plan) { return client.isReady() && offer(plan) != null && EntitlementClient.configured(); }
    public void purchase(String plan) {
        if (!ready(plan)) { listener.message("Pembayaran belum tersedia. Aktifkan produk di toko dan layanan verifikasi terlebih dahulu."); return; }
        var item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).setOfferToken(offer(plan).getOfferToken()).build();
        var result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(List.of(item)).build());
        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) listener.message("Toko belum dapat membuka pembayaran. Coba lagi nanti.");
    }
    public void restore(boolean explicit) {
        if (!client.isReady()) { if (explicit) listener.message("Google Play belum terhubung. Periksa koneksi dan akun toko."); return; }
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(), (result, purchases) -> {
            if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) { if (explicit) ui(() -> listener.message("Belum dapat memeriksa pembelian. Coba lagi.")); return; }
            boolean found = false;
            for (Purchase purchase : purchases) if (purchase.getProducts().contains("jeda_tema")) { found = true; process(purchase); }
            if (!found) {
                // Play's authoritative successful empty result revokes a cached grant.
                activity.getSharedPreferences("themeBilling", 0).edit().remove("entitlement").remove("purchaseToken").apply();
                if (explicit) ui(() -> listener.message("Tidak ada langganan Jeda aktif pada akun Google Play ini."));
                ui(listener::changed);
            }
        });
    }
    private void process(Purchase purchase) {
        if (purchase.getPurchaseState() == Purchase.PurchaseState.PENDING) { ui(() -> listener.message("Pembayaran masih tertunda. Tema aktif setelah transaksi disetujui toko.")); return; }
        if (purchase.getPurchaseState() != Purchase.PurchaseState.PURCHASED) return;
        // Persist pending verification so a network failure can be retried; never grant from this alone.
        activity.getSharedPreferences("themeBilling", 0).edit().putString("purchaseToken", purchase.getPurchaseToken()).apply();
        EntitlementClient.verifyPurchase(activity, purchase.getPurchaseToken(), (active, message) -> ui(() -> {
            listener.changed(); if (active) listener.message(message);
            else listener.message(message);
        }));
        // Acknowledgement is done by the backend after Google verification, including retries.
    }
    @Override public void onPurchasesUpdated(BillingResult result, List<Purchase> purchases) {
        if (result.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase p : purchases) if (p.getProducts().contains("jeda_tema")) process(p);
        } else if (result.getResponseCode() == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) restore(true);
        else if (result.getResponseCode() != BillingClient.BillingResponseCode.USER_CANCELED) ui(() -> listener.message("Transaksi belum berhasil. Periksa Google Play sebelum mencoba lagi."));
    }
    public void close() { client.endConnection(); }
}
