package id.jeda.kebun;

import org.junit.Test;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import static org.junit.Assert.*;

public class DayClockTest {
    private final ZoneId jakarta=ZoneId.of("Asia/Jakarta");
    private long time(String local,ZoneId zone){
        return ZonedDateTime.parse(local+"["+zone+"]").toInstant().toEpochMilli();
    }
    @Test public void localMidnightStartsNewDay(){
        assertEquals("24:00:00",DayClock.remaining(time("2026-11-25T00:00:00+07:00",jakarta),jakarta));
    }
    @Test public void afternoonHasOnlyRemainingHours(){
        assertEquals("10:40:05",DayClock.remaining(time("2026-11-25T13:19:55+07:00",jakarta),jakarta));
    }
    @Test public void lastMillisecondAndYearRollover(){
        long next=time("2027-01-01T00:00:00+07:00",jakarta);
        assertEquals(next,DayClock.nextMidnight(next-1,jakarta));
        assertEquals("00:00:01",DayClock.remaining(next-1,jakarta));
        assertEquals("24:00:00",DayClock.remaining(next,jakarta));
    }
    @Test public void changingZoneChangesEndOfDay(){
        long now=time("2026-11-25T13:00:00+07:00",jakarta);
        assertEquals("11:00:00",DayClock.remaining(now,jakarta));
        assertEquals("09:00:00",DayClock.remaining(now,ZoneId.of("Asia/Jayapura")));
    }
    @Test public void daylightSavingFollowsRealMidnight(){
        ZoneId zone=ZoneId.of("America/New_York");
        assertEquals("23:00:00",DayClock.remaining(time("2026-03-08T00:00:00-05:00",zone),zone));
        assertEquals("25:00:00",DayClock.remaining(time("2026-11-01T00:00:00-04:00",zone),zone));
    }
}
