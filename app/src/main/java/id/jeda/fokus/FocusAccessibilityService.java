package id.jeda.fokus;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;

public final class FocusAccessibilityService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FocusPreferences prefs;
    private WindowManager windows;
    private View overlay;
    private String showing = "";
    private Rect lastBounds;
    private long lastRefresh;
    private final Runnable pulse = new Runnable() {
        @Override public void run() {
            inspect();
            if (System.currentTimeMillis() - lastRefresh > 3600000L) {
                lastRefresh = System.currentTimeMillis(); EntitlementClient.refreshSaved(FocusAccessibilityService.this);
            }
            handler.postDelayed(this, 500);
        }
    };
    private final Runnable inspectLater = this::inspect;
    @Override protected void onServiceConnected() {
        prefs = new FocusPreferences(this); windows = getSystemService(WindowManager.class);
        handler.post(pulse);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        handler.removeCallbacks(inspectLater); handler.postDelayed(inspectLater, 90);
    }
    @Override public void onInterrupt() { hide(); }
    @Override public boolean onUnbind(Intent intent) { handler.removeCallbacksAndMessages(null); hide(); return super.onUnbind(intent); }
    @Override public void onDestroy() { handler.removeCallbacksAndMessages(null); hide(); super.onDestroy(); }
    private void inspect() {
        try {
            if (prefs == null || !prefs.active() || getSystemService(KeyguardManager.class).isKeyguardLocked()
                    || !getSystemService(PowerManager.class).isInteractive()) { hide(); return; }
            AccessibilityNodeInfo root = null;
            for (AccessibilityWindowInfo window : getWindows()) {
                if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window.isActive()) { root = window.getRoot(); break; }
            }
            if (root == null) { hide(); return; }
            String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
            AppCatalog.SocialApp app = AppCatalog.find(pkg);
            boolean pro = EntitlementClient.active(this);
            if (app == null || !prefs.selected(app.key()) || !prefs.consent()) { hide(); return; }
            if (!pro) {
                String freeApp = "";
                for (var a : AppCatalog.APPS) if (prefs.selected(a.key())) { freeApp = a.key(); break; }
                if (!app.key().equals(freeApp) || !prefs.mode().equals("timer")) { hide(); return; }
            }
            Rect bounds = new Rect(); root.getBoundsInScreen(bounds);
            ArrayList<RuleEngine.Element> elements = new ArrayList<>();
            collect(root, elements, bounds, 0);
            RuleEngine.Decision decision = RuleEngine.evaluate(new RuleEngine.Snapshot(pkg, elements), pro && prefs.strict(app.key()));
            if (decision == RuleEngine.Decision.BLOCK_FEED || decision == RuleEngine.Decision.BLOCK_APP) show(app, decision, bounds);
            else hide();
        } catch (RuntimeException ignored) { hide(); } // A stale social-app tree must never trap the user.
    }
    private void collect(AccessibilityNodeInfo node, ArrayList<RuleEngine.Element> output, Rect screen, int depth) {
        if (node == null || output.size() >= 450 || depth > 22 || !node.isVisibleToUser()) return;
        Rect r = new Rect(); node.getBoundsInScreen(r);
        if (!Rect.intersects(r, screen)) return;
        String id = node.getViewIdResourceName();
        String navLabel = "";
        boolean navPosition = r.centerY() > screen.top + screen.height() * .72 || (id != null && (id.contains("tab") || id.contains("navigation")));
        if (node.isSelected() && node.isClickable() && navPosition && r.height() < dp(150)) {
            // Only a selected navigation control's description; never read node.getText().
            CharSequence d = node.getContentDescription();
            if (d != null && d.length() < 100) {
                navLabel = d.toString().split(",")[0].replaceAll("(?i)\\s+tab$", "").trim();
            }
        }
        output.add(new RuleEngine.Element(id, node.isSelected(), node.isScrollable(), navLabel));
        for (int i = 0; i < Math.min(node.getChildCount(), 60) && output.size() < 450; i++) collect(node.getChild(i), output, screen, depth + 1);
    }
    private int dp(int n) { return Math.round(getResources().getDisplayMetrics().density * n); }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        t.setPadding(dp(12), dp(7), dp(12), dp(7)); return t;
    }
    private GradientDrawable background(int color, int radius) { var b = new GradientDrawable(); b.setColor(color); b.setCornerRadius(dp(radius)); return b; }
    @android.annotation.SuppressLint("RtlHardcoded") // Accessibility bounds are physical screen coordinates.
    private void show(AppCatalog.SocialApp app, RuleEngine.Decision decision, Rect bounds) {
        String key = app.key() + decision;
        if (overlay != null && key.equals(showing) && bounds.equals(lastBounds)) return;
        boolean newEntry = overlay == null || !key.equals(showing);
        hide();
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setGravity(Gravity.CENTER);
        body.setPadding(dp(20), dp(10), dp(20), dp(10)); body.setBackgroundColor(0xfff1f1e7);
        body.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        body.addView(label("Ⅱ", 44, 0xff5653d9, true));
        body.addView(label(decision == RuleEngine.Decision.BLOCK_APP ? "APLIKASI DIBLOKIR" : "FEED DIHENTIKAN", 11, 0xff5653d9, true));
        body.addView(label("Waktumu berharga.", 25, 0xff222536, true));
        body.addView(label(decision == RuleEngine.Decision.BLOCK_APP ? app.name() + " sedang diblokir penuh." : "Feed " + app.name() + " ditutup.\nGunakan navigasi aplikasi untuk fitur lain.", 14, 0xff656778, false));
        Button back = new Button(this); back.setText(R.string.go_back); back.setTextColor(Color.WHITE); back.setAllCaps(false);
        back.setBackground(background(0xff5653d9, 16)); body.addView(back, new LinearLayout.LayoutParams(-1, dp(48)));
        back.setOnClickListener(v -> { hide(); performGlobalAction(GLOBAL_ACTION_BACK); });
        TextView settings = label("Buka pengaturan Jeda", 13, 0xff5653d9, true);
        settings.setPadding(dp(8), dp(16), dp(8), dp(16)); body.addView(settings);
        settings.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)));
        int top = Math.max(0, bounds.top);
        int bottom = Math.min(getResources().getDisplayMetrics().heightPixels, bounds.bottom);
        if (decision == RuleEngine.Decision.BLOCK_FEED) { top += dp(88); bottom -= dp(88); }
        if (bottom - top < dp(240)) { hide(); return; } // Small split-screen: no unsafe interception.
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(Math.max(1, bounds.width()), bottom - top,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE);
        lp.gravity = Gravity.TOP | Gravity.LEFT; lp.x = Math.max(0, bounds.left); lp.y = top;
        try {
            windows.addView(body, lp); overlay = body; showing = key; lastBounds = new Rect(bounds);
            if (newEntry) prefs.countBlock(app.packages().get(0));
        } catch (RuntimeException ignored) { overlay = null; showing = ""; }
    }
    private void hide() {
        if (overlay != null && windows != null) try { windows.removeViewImmediate(overlay); } catch (RuntimeException ignored) {}
        overlay = null; showing = ""; lastBounds = null;
    }
}
