package id.jeda.fokus;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Calendar;

public final class FocusPreferences {
    private final SharedPreferences p;
    public FocusPreferences(Context context) { p = context.getSharedPreferences("jeda", Context.MODE_PRIVATE); }
    public SharedPreferences raw() { return p; }
    public boolean consent() { return p.getBoolean("consent", false); }
    public void consent(boolean value) { p.edit().putBoolean("consent", value).apply(); }
    public boolean enabled() { return p.getBoolean("enabled", false); }
    public void enabled(boolean value) { p.edit().putBoolean("enabled", value).putLong("pausedUntil", 0).apply(); }
    public boolean selected(String key) { return p.getBoolean("app_" + key, BuildConfig.DEBUG || key.equals("instagram")); }
    public void selected(String key, boolean value) { p.edit().putBoolean("app_" + key, value).apply(); }
    public boolean strict(String key) { return p.getBoolean("strict_" + key, false); }
    public void strict(String key, boolean value) { p.edit().putBoolean("strict_" + key, value).apply(); }
    public int selectedCount() { int n = 0; for (var app : AppCatalog.APPS) if (selected(app.key())) n++; return n; }
    public String mode() { return p.getString("mode", "timer"); }
    public int start() { return p.getInt("start", 8 * 60); }
    public int end() { return p.getInt("end", 17 * 60); }
    public long endsAt() { return p.getLong("endsAt", 0); }
    public long pausedUntil() { return p.getLong("pausedUntil", 0); }
    public void timer(int minutes) { p.edit().putString("mode", "timer").putLong("endsAt", System.currentTimeMillis() + minutes * 60000L).putBoolean("enabled", true).putLong("pausedUntil", 0).apply(); }
    public void always() { p.edit().putString("mode", "always").putBoolean("enabled", true).putLong("pausedUntil", 0).apply(); }
    public void schedule(int start, int end) { p.edit().putString("mode", "schedule").putInt("start", start).putInt("end", end).putBoolean("enabled", true).putLong("pausedUntil", 0).apply(); }
    public void pause(int minutes) { p.edit().putLong("pausedUntil", System.currentTimeMillis() + minutes * 60000L).apply(); }
    public boolean active() {
        Calendar c = Calendar.getInstance();
        return consent() && FocusWindow.active(enabled(), mode(), System.currentTimeMillis(), pausedUntil(), endsAt(), c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), start(), end());
    }
    public void countBlock(String packageName) {
        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        int count = day.equals(p.getString("day", "")) ? p.getInt("blocks", 0) : 0;
        p.edit().putString("day", day).putInt("blocks", count + 1).apply();
    }
    public int blocks() {
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        return today.equals(p.getString("day", "")) ? p.getInt("blocks", 0) : 0;
    }
    public void clear() { p.edit().clear().apply(); }
}
