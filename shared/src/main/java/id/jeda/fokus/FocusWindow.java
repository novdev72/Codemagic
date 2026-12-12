package id.jeda.fokus;

public final class FocusWindow {
    public static boolean contains(int minuteOfDay, int start, int end) {
        if (start < 0 || start >= 1440 || end < 0 || end >= 1440 || start == end) return false;
        return start < end ? minuteOfDay >= start && minuteOfDay < end : minuteOfDay >= start || minuteOfDay < end;
    }
    public static boolean active(boolean enabled, String mode, long now, long pausedUntil, long endsAt, int minute, int start, int end) {
        if (!enabled || now < pausedUntil) return false;
        return switch (mode) {
            case "timer" -> endsAt > now;
            case "schedule" -> contains(minute, start, end);
            case "always" -> true;
            default -> false;
        };
    }
    private FocusWindow() {}
}
