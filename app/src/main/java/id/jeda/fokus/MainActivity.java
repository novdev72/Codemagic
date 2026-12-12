package id.jeda.fokus;

import android.app.*;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity implements BillingManager.Listener {
    static final int BG = 0xfff7f7f0, INK = 0xff252638, MUTED = 0xff737582, PURPLE = 0xff5653d9, LIME = 0xffdffe8c;
    private FocusPreferences prefs;
    private BillingManager billing;
    private LinearLayout root, content;
    private int tab;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clock = new Runnable() { @Override public void run() { if (tab == 0) render(); handler.postDelayed(this, 30000); } };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); prefs = new FocusPreferences(this);
        if (state != null) tab = state.getInt("tab", 0);
        billing = new BillingManager(this, this); render();
    }
    @Override protected void onResume() { super.onResume(); render(); billing.connect(); EntitlementClient.refreshSaved(this); handler.removeCallbacks(clock); handler.postDelayed(clock, 30000); }
    @Override protected void onPause() { handler.removeCallbacks(clock); super.onPause(); }
    @Override protected void onDestroy() { billing.close(); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle out) { out.putInt("tab", tab); super.onSaveInstanceState(out); }
    @Override public void changed() { render(); }
    @Override public void message(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }
    int dp(int n) { return Math.round(getResources().getDisplayMetrics().density * n); }
    GradientDrawable bg(int color, int radius) { var d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(dp(3), 1f);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES); return t;
    }
    LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    void gap(LinearLayout parent, int height) { parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height))); }
    void paragraph(LinearLayout parent, String s) { TextView t = text(s, 14, MUTED, false); parent.addView(t); gap(parent, 12); }
    LinearLayout card(LinearLayout parent, int color) {
        LinearLayout c = column(); c.setPadding(dp(20), dp(20), dp(20), dp(20)); c.setBackground(bg(color, 24));
        parent.addView(c, new LinearLayout.LayoutParams(-1, -2)); return c;
    }
    Button button(String title, int color, int fg, Runnable click) {
        Button b = new Button(this); b.setText(title); b.setAllCaps(false); b.setTextSize(15); b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(fg); b.setBackground(bg(color, 16)); b.setMinHeight(dp(50)); b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setOnClickListener(v -> click.run()); return b;
    }
    void action(LinearLayout parent, String title, Runnable click) { parent.addView(button(title, PURPLE, Color.WHITE, click), new LinearLayout.LayoutParams(-1, dp(52))); }
    boolean serviceEnabled() {
        AccessibilityManager am = getSystemService(AccessibilityManager.class);
        for (AccessibilityServiceInfo info : am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (info.getResolveInfo().serviceInfo.packageName.equals(getPackageName())) return true;
        }
        return false;
    }
    void render() {
        if (isFinishing() || isDestroyed()) return;
        root = column(); root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) { Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); root.setPadding(i.left, i.top, i.right, i.bottom); }
            else root.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout head = row(); head.setPadding(dp(24), dp(15), dp(24), dp(12));
        TextView logo = text("Ⅱ", 23, PURPLE, true); head.addView(logo); TextView brand = text("  jeda", 25, INK, true); head.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = text(BuildConfig.DEBUG ? "EDISI UJI" : (EntitlementClient.active(this) ? "PRO" : "GRATIS"), 10, PURPLE, true);
        badge.setBackground(bg(0xffe9e8ff, 20)); badge.setPadding(dp(12), dp(8), dp(12), dp(8)); head.addView(badge); root.addView(head);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        content = column(); content.setPadding(dp(24), dp(14), dp(24), dp(24)); scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (tab == 0) home(); else if (tab == 1) apps(); else if (tab == 2) pro(); else guide();
        LinearLayout nav = row(); nav.setPadding(dp(10), dp(8), dp(10), dp(8)); nav.setBackgroundColor(Color.WHITE);
        String[] tabs = {"Beranda", "Aplikasi", "Pro", "Panduan"};
        for (int i = 0; i < tabs.length; i++) {
            final int target = i;
            Button n = button(tabs[i], tab == i ? 0xffe9e8ff : Color.WHITE, tab == i ? PURPLE : MUTED, () -> { tab = target; render(); });
            n.setTextSize(12); nav.addView(n, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        root.addView(nav); setContentView(root); root.requestApplyInsets();
    }
    void home() {
        content.addView(text("LEBIH SADAR. LEBIH HADIR.", 10, MUTED, true)); gap(content, 12);
        content.addView(text("Ambil kembali\nwaktumu.", 36, INK, true)); gap(content, 12);
        paragraph(content, "Tetap terhubung, tanpa terseret scroll tanpa akhir.");
        LinearLayout focus = card(content, PURPLE);
        boolean ready = prefs.consent() && serviceEnabled();
        boolean active = ready && prefs.active();
        focus.addView(text(active ? "●  PERLINDUNGAN AKTIF" : "○  PERLINDUNGAN BELUM AKTIF", 10, LIME, true)); gap(focus, 12);
        focus.addView(text(active ? "Ruang untuk fokus." : "Mulai dengan jeda kecil.", 23, Color.WHITE, true)); gap(focus, 8);
        String status = !ready ? "Aktifkan izin, lalu pilih aplikasi yang ingin dilindungi." : prefs.pausedUntil() > System.currentTimeMillis() ? "Sedang dijeda sampai " + time(prefs.pausedUntil()) : prefs.mode().equals("timer") && prefs.active() ? "Sesi berakhir pukul " + time(prefs.endsAt()) : prefs.mode().equals("schedule") && prefs.enabled() ? "Jadwal harian " + hm(prefs.start()) + " - " + hm(prefs.end()) : active ? "Mode selalu aktif. Kamu tetap bisa mengatur perlindungan." : "Pilih durasi untuk memulai sesi fokus.";
        TextView statusText = text(status, 13, 0xffe2e1ff, false); focus.addView(statusText); gap(focus, 20);
        focus.addView(button(!ready ? "Aktifkan perlindungan" : active ? "Jeda 5 menit" : "Mulai fokus 25 menit", LIME, INK, () -> {
            if (!ready) permission(); else if (active) { prefs.pause(5); render(); } else startTimer(25);
        }), new LinearLayout.LayoutParams(-1, dp(52)));
        gap(content, 18);
        LinearLayout stats = row();
        stat(stats, String.valueOf(prefs.blocks()), "blokir hari ini"); stat(stats, String.valueOf(prefs.selectedCount()), "aplikasi dipilih");
        content.addView(stats); gap(content, 22);
        content.addView(text("Ritme fokusmu", 20, INK, true)); gap(content, 12);
        LinearLayout durations = row();
        for (int m : new int[]{25, 50, 90}) {
            Button b = button(m + " mnt", 0xffe9e8ff, PURPLE, () -> startTimer(m));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1); lp.setMargins(0, 0, dp(6), 0); durations.addView(b, lp);
        }
        content.addView(durations); gap(content, 10);
        LinearLayout modes = row();
        Button always = button("Selalu aktif", Color.WHITE, INK, () -> premiumAction(() -> { if (ensurePermission()) { prefs.always(); render(); } }));
        Button schedule = button("Atur jadwal", Color.WHITE, INK, () -> premiumAction(this::schedule));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, dp(50), 1); ml.setMargins(0, 0, dp(7), 0); modes.addView(always, ml); modes.addView(schedule, new LinearLayout.LayoutParams(0, dp(50), 1)); content.addView(modes); gap(content, 18);
        LinearLayout note = card(content, 0xffeaf0df); note.addView(text("Chat tetap punya ruang", 16, INK, true)); gap(note, 7);
        paragraph(note, "Mode selektif menutup feed yang dikenali. Jika tampilan aplikasi berubah, gunakan blokir penuh sementara. Navigasi di atas dan bawah tetap terbuka pada mode selektif.");
        if (BuildConfig.DEBUG) { gap(content, 14); paragraph(content, "Edisi uji: seluruh fitur terbuka untuk pengujian. Belum terhubung ke pembayaran produksi. Akurasi pada media sosial perlu diuji di perangkatmu."); }
        if (prefs.enabled()) { gap(content, 6); content.addView(button("Akhiri perlindungan", 0xffecece5, MUTED, () -> { prefs.enabled(false); render(); }), new LinearLayout.LayoutParams(-1, dp(48))); }
    }
    void stat(LinearLayout parent, String value, String title) {
        LinearLayout c = column(); c.setPadding(dp(18), dp(16), dp(10), dp(16)); c.setBackground(bg(Color.WHITE, 18));
        c.addView(text(value, 25, INK, true)); c.addView(text(title, 11, MUTED, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.setMargins(0, 0, dp(8), 0); parent.addView(c, lp);
    }
    void apps() {
        content.addView(text("Pilih yang perlu\ndiberi batas.", 30, INK, true)); gap(content, 12);
        paragraph(content, "Aturan tersedia untuk 8 layanan. Deteksi selektif masih eksperimental dan tidak mencakup semua versi, bahasa, aplikasi Lite, atau akses melalui browser.");
        for (var app : AppCatalog.APPS) {
            LinearLayout c = card(content, Color.WHITE), line = row();
            TextView icon = text(app.monogram(), 17, Color.WHITE, true); icon.setGravity(Gravity.CENTER); icon.setBackground(bg(app.color(), 14));
            line.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout copy = column(); copy.setPadding(dp(12), 0, 0, 0); copy.addView(text(app.name(), 16, INK, true));
            String installed = installed(app) ? "Terpasang" : "Belum terpasang"; copy.addView(text(installed, 11, MUTED, false));
            line.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            Switch toggle = new Switch(this); toggle.setContentDescription("Lindungi " + app.name()); toggle.setChecked(prefs.selected(app.key()));
            toggle.setThumbTintList(ColorStateList.valueOf(PURPLE)); toggle.setOnCheckedChangeListener((v, checked) -> {
                if (checked && !EntitlementClient.active(this) && prefs.selectedCount() >= 1) { toggle.setChecked(false); tab = 2; render(); return; }
                prefs.selected(app.key(), checked);
            }); line.addView(toggle); c.addView(line); gap(c, 12);
            c.addView(text(app.detail(), 12, MUTED, false)); gap(c, 6);
            String label = prefs.strict(app.key()) ? "Mode: blokir seluruh aplikasi  ›" : "Mode: selektif (eksperimental)  ›";
            c.addView(button(label, 0xfff4f4ed, PURPLE, () -> new AlertDialog.Builder(this).setTitle("Mode " + app.name())
                .setSingleChoiceItems(new String[]{"Selektif - feed yang dikenali", "Blokir seluruh aplikasi - termasuk chat"}, prefs.strict(app.key()) ? 1 : 0, (d, which) -> {
                    d.dismiss(); premiumAction(() -> { prefs.strict(app.key(), which == 1); render(); });
                }).setNegativeButton("Batal", null).show()), new LinearLayout.LayoutParams(-1, dp(48)));
            gap(content, 12);
        }
        paragraph(content, "Daftar ini bukan jaminan kompatibilitas. Jika feed masih bisa digeser, periksa izin atau pilih blokir penuh. Aplikasi lain di luar daftar belum didukung.");
    }
    boolean installed(AppCatalog.SocialApp app) { for (String p : app.packages()) try { getPackageManager().getPackageInfo(p, 0); return true; } catch (Exception ignored) {} return false; }
    void pro() {
        content.addView(text("Lebih fokus.\nLebih leluasa.", 32, INK, true)); gap(content, 12);
        paragraph(content, "Jeda Pro membuka semua pilihan aplikasi, blokir penuh, sesi 50/90 menit, mode selalu aktif, dan jadwal harian.");
        if (BuildConfig.DEBUG) { LinearLayout n = card(content, 0xffeaf0df); paragraph(n, "Edisi uji ini membuka Pro untuk pengujian. Kartu di bawah adalah konfigurasi paket; pembayaran hanya dapat aktif setelah toko dan server disiapkan."); gap(content, 16); }
        plan("Tahunan", "yearly", "Rp100.000", "per tahun", "Target hemat Rp20.000 dibanding 12 bulan paket bulanan.", true);
        plan("Bulanan", "monthly", "Rp10.000", "per bulan", "Mulai kecil. Perpanjangan otomatis setiap bulan.", false);
        paragraph(content, "Harga pada layar pembayaran toko berlaku. Langganan diperpanjang otomatis sampai dibatalkan melalui Google Play. Pembatalan menghentikan perpanjangan; akses berlanjut sampai akhir masa aktif. Pembelian Android dan iOS dikelola terpisah.");
        action(content, "Pulihkan pembelian", () -> billing.restore(true)); gap(content, 10);
        content.addView(button("Kelola / batalkan langganan", Color.WHITE, PURPLE, () -> open("https://play.google.com/store/account/subscriptions")), new LinearLayout.LayoutParams(-1, dp(50))); gap(content, 14);
        content.addView(button("Privasi & ketentuan", 0xffecece5, MUTED, this::legal), new LinearLayout.LayoutParams(-1, dp(48)));
    }
    void plan(String title, String id, String target, String period, String note, boolean recommended) {
        LinearLayout c = card(content, recommended ? 0xffe9e8ff : Color.WHITE);
        c.addView(text(title + (recommended ? "   ·   PILIHAN HEMAT" : ""), 15, PURPLE, true)); gap(c, 10);
        String store = billing.price(id); c.addView(text(store == null ? target : store, 31, INK, true));
        c.addView(text(period + (store == null ? " · target harga, belum aktif di toko" : " · harga dari Google Play"), 12, MUTED, false)); gap(c, 10);
        paragraph(c, note);
        boolean alreadyActive = !BuildConfig.DEBUG && EntitlementClient.active(this);
        Button buy = button(alreadyActive ? "Kelola paket aktif" : billing.ready(id) ? "Pilih " + title.toLowerCase(Locale.ROOT) : "Belum tersedia di toko", PURPLE, Color.WHITE,
            () -> { if (alreadyActive) open("https://play.google.com/store/account/subscriptions"); else billing.purchase(id); });
        buy.setEnabled(alreadyActive || billing.ready(id)); buy.setAlpha(buy.isEnabled() ? 1f : .45f); c.addView(buy, new LinearLayout.LayoutParams(-1, dp(50))); gap(content, 14);
    }
    void guide() {
        content.addView(text("Mulai tanpa\nbingung.", 32, INK, true)); gap(content, 18);
        step("01", "Pilih aplikasi", "Buka tab Aplikasi. Pilih layanan yang ingin diberi batas, lalu tentukan mode selektif atau blokir seluruh aplikasi.");
        step("02", "Berikan izin dengan sadar", "Tekan Aktifkan perlindungan, baca penjelasan, lalu setujui. Di pengaturan Aksesibilitas, buka Jeda dan aktifkan. Kembali ke Jeda untuk memulai sesi.");
        step("03", "Mulai sesi fokus", "Tekan Mulai fokus 25 menit. Coba buka feed. Pada layar yang dikenali, penutup Jeda akan tampil. Coba DM, pencarian, dan fitur lain untuk menguji kompatibilitas.");
        step("04", "Sesuaikan bila perlu", "Jika feed lolos, gunakan blokir penuh. Mode ini juga menutup chat aplikasi tersebut. Jeda 5 menit atau Akhiri perlindungan tersedia di Beranda.");
        step("05", "Periksa status izin", "Beberapa ponsel menghentikan layanan latar belakang. Periksa kembali pengaturan Aksesibilitas jika perlindungan berhenti. Android dapat meminta Izinkan setelan terbatas untuk APK uji; lakukan hanya untuk aplikasi yang kamu percayai.");
        LinearLayout note = card(content, 0xffeaf0df); note.addView(text("Batas kemampuan", 17, INK, true)); gap(note, 8);
        paragraph(note, "Tidak ada jaminan memblokir semua jalur scroll. Mode selektif menyisakan navigasi atas/bawah dan mengizinkan layar yang tidak dikenali. Browser, aplikasi kloning/Lite, layar terbagi kecil, dan perubahan tampilan bisa lolos. Pilih blokir penuh jika kamu butuh batas lebih tegas.");
        paragraph(note, "Versi iPhone menggunakan penyaring Safari dan opsi blokir seluruh aplikasi melalui Screen Time. Feed native Instagram/TikTok tidak dapat ditutup terpisah dari DM dengan API publik iOS."); gap(content, 14);
        action(content, "Periksa / aktifkan izin", this::permission); gap(content, 10);
        content.addView(button("Privasi & data", Color.WHITE, PURPLE, this::legal), new LinearLayout.LayoutParams(-1, dp(48))); gap(content, 12);
        content.addView(button("Hapus data lokal & hentikan", 0xfff4e8e4, 0xffa34c36, () -> new AlertDialog.Builder(this).setTitle("Hapus data lokal?")
            .setMessage("Pilihan aplikasi, statistik dan verifikasi lokal akan dihapus. Langganan toko tetap berjalan sampai kamu membatalkannya di Google Play.")
            .setNegativeButton("Batal", null).setPositiveButton("Hapus", (d, w) -> { prefs.clear(); render(); }).show()), new LinearLayout.LayoutParams(-1, dp(48)));
    }
    void step(String n, String title, String description) { content.addView(text(n + "   " + title, 17, INK, true)); gap(content, 7); paragraph(content, description); gap(content, 12); }
    void legal() {
        new AlertDialog.Builder(this).setTitle("Privasi & ketentuan")
            .setMessage("Pemblokir membaca ID elemen, posisi/status navigasi, nama paket aplikasi aktif yang didukung, dan penanda area scroll. Tidak menyimpan tangkapan layar, isi pesan, kata sandi, atau riwayat konten. Statistik hanya berupa jumlah blokir lokal. Tidak ada iklan atau analitik.\n\nToken pembelian dikirim melalui HTTPS ke server pemilik Jeda dan Google untuk verifikasi langganan. Server contoh tidak menyimpan token. Harga dan masa aktif mengikuti toko. Tautan kebijakan publik wajib diisi sebelum rilis.")
            .setPositiveButton("Tutup", null)
            .setNeutralButton("Privasi", (d, w) -> { if (BuildConfig.PRIVACY_URL.isBlank()) message("Kebijakan lokal tersedia di paket panduan. URL publik belum dikonfigurasi untuk edisi uji."); else open(BuildConfig.PRIVACY_URL); })
            .setNegativeButton("Ketentuan", (d, w) -> { if (BuildConfig.TERMS_URL.isBlank()) message("Ketentuan lokal tersedia di paket panduan. URL publik belum dikonfigurasi untuk edisi uji."); else open(BuildConfig.TERMS_URL); }).show();
    }
    void permission() {
        new AlertDialog.Builder(this).setTitle("Izin Aksesibilitas untuk Jeda")
            .setMessage("Jeda memakai layanan Aksesibilitas untuk membaca struktur tampilan aplikasi media sosial pilihanmu: ID elemen, posisi, status navigasi dan penanda scroll. Android memberikan kemampuan membaca konten layar; kode Jeda tidak membaca teks isi pesan atau kata sandi, tidak merekam layar, dan tidak menyimpan atau mengirim data tampilan.\n\nData ini diproses di perangkat untuk menutup feed yang dikenali. Jeda menampilkan penutup di area feed; blokir penuh menutup seluruh layar aplikasi pilihan. Izin ini tidak digunakan untuk iklan atau analitik.\n\nKamu bisa menolak dan tetap membuka pengaturan Jeda. Izin dapat dicabut kapan saja melalui Aksesibilitas. Saat ditolak, pemblokiran tidak aktif.")
            .setNegativeButton("Tidak setuju", (d, w) -> { prefs.consent(false); prefs.enabled(false); render(); })
            .setPositiveButton("Setuju & buka pengaturan", (d, w) -> { prefs.consent(true); startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }).show();
    }
    boolean ensurePermission() { if (!prefs.consent() || !serviceEnabled()) { permission(); return false; } return true; }
    void startTimer(int minutes) {
        if (minutes != 25 && !EntitlementClient.active(this)) { tab = 2; render(); return; }
        if (prefs.selectedCount() == 0) { message("Pilih setidaknya satu aplikasi lebih dulu."); tab = 1; render(); return; }
        if (ensurePermission()) { prefs.timer(minutes); render(); }
    }
    void premiumAction(Runnable action) { if (!EntitlementClient.active(this)) { tab = 2; render(); } else action.run(); }
    void schedule() {
        if (!ensurePermission()) return;
        var start = new TimePickerDialog(this, (view, h, m) -> new TimePickerDialog(this, (v, eh, em) -> {
            if (h * 60 + m == eh * 60 + em) { message("Jam mulai dan selesai harus berbeda."); return; }
            prefs.schedule(h * 60 + m, eh * 60 + em); render();
        }, prefs.end() / 60, prefs.end() % 60, true).show(), prefs.start() / 60, prefs.start() % 60, true);
        start.setTitle("Mulai fokus setiap hari"); start.show();
    }
    void open(String url) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException ignored) { message("Tidak ada aplikasi untuk membuka tautan ini."); } }
    String time(long ms) { return new java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ms)); }
    String hm(int minutes) { return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60); }
}
