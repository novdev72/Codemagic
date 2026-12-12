package id.jeda.fokus;

import org.junit.Test;
import static org.junit.Assert.*;

public class FocusWindowTest {
    @Test public void normalScheduleStartInclusiveEndExclusive() { assertTrue(FocusWindow.contains(480, 480, 1020)); assertFalse(FocusWindow.contains(1020, 480, 1020)); }
    @Test public void overnightSchedule() { assertTrue(FocusWindow.contains(1380, 1320, 420)); assertTrue(FocusWindow.contains(120, 1320, 420)); assertFalse(FocusWindow.contains(800, 1320, 420)); }
    @Test public void equalAndInvalidBoundsDisabled() { assertFalse(FocusWindow.contains(400, 400, 400)); assertFalse(FocusWindow.contains(400, -1, 1500)); }
    @Test public void disabledBeatsMode() { assertFalse(FocusWindow.active(false, "always", 100, 0, 1000, 500, 0, 0)); }
    @Test public void pauseExpiresExactly() { assertFalse(FocusWindow.active(true, "always", 99, 100, 0, 0, 0, 0)); assertTrue(FocusWindow.active(true, "always", 100, 100, 0, 0, 0, 0)); }
    @Test public void timerCannotOutliveEnd() { assertTrue(FocusWindow.active(true, "timer", 99, 0, 100, 0, 0, 0)); assertFalse(FocusWindow.active(true, "timer", 100, 0, 100, 0, 0, 0)); }
    @Test public void unknownModeInactive() { assertFalse(FocusWindow.active(true, "other", 1, 0, 100, 0, 0, 0)); }
}
