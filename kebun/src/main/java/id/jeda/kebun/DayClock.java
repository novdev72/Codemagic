package id.jeda.kebun;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;

final class DayClock {
    static long nextMidnight(long now, ZoneId zone) {
        return Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
                .atStartOfDay(zone).toInstant().toEpochMilli();
    }

    static String remaining(long now, ZoneId zone) {
        long seconds = (nextMidnight(now, zone) - now + 999) / 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
