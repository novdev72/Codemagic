package id.jeda.kebun;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class GardenStateTest {
    private final Map<String,Object> values=new HashMap<>();
    private final GardenState state=new GardenState((SharedPreferences)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
        if(m.getName().equals("edit"))return Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{SharedPreferences.Editor.class},(e,set,args)->{
            if(set.getName().startsWith("put"))values.put((String)args[0],args[1]);
            if(set.getName().equals("remove"))values.remove(args[0]);
            return set.getName().equals("apply")?null:e;
        });
        if(m.getName().equals("contains"))return values.containsKey(a[0]);
        return values.getOrDefault(a[0],a[1]);
    }));
    @Test public void disabledAndPausedLeavePreferences(){state.put("timing","always");state.put("consent",true);state.activate();assertTrue(state.active());state.pause(5);assertFalse(state.active());state.pause(0);assertTrue(state.active());state.disable();assertFalse(state.active());assertEquals("always",state.timing());}
    @Test public void noConsentNoIntervention(){state.put("timing","always");state.activate();assertFalse(state.active());}
    @Test public void usageIsSeparateByFeedAndDay(){state.addUsage(Feed.INSTAGRAM,"day1",1200);state.addUsage(Feed.INSTAGRAM,"day1",1100);assertEquals(2300,state.usage(Feed.INSTAGRAM,"day1"));assertEquals(0,state.usage(Feed.YOUTUBE,"day1"));assertEquals(0,state.usage(Feed.INSTAGRAM,"day2"));}
    @Test public void completionCountedOnce(){state.activate();values.put("end",System.currentTimeMillis()-1);state.reconcile();state.reconcile();assertTrue(values.containsKey("completedAt"));assertEquals(1,values.get("sessions."+GardenState.date()));assertFalse(state.on());}
    @Test public void disabledSessionIsNotCompleted(){state.activate();state.disable();state.reconcile();assertFalse(values.containsKey("completedAt"));assertFalse(values.containsKey("sessions."+GardenState.date()));}
    @Test public void recordsOnlyChosenFeeds(){assertTrue(state.selected(Feed.INSTAGRAM));assertFalse(state.selected(Feed.TIKTOK));state.put("app.INSTAGRAM",false);assertFalse(state.any());}

    private final AwaySchedule away=new AwaySchedule(state.p);
    private static final java.util.Set<String> APPS=java.util.Collections.singleton("game.fokus");
    @Test public void upgradingKeepsExistingFeaturesIndependent(){
        state.activate();
        assertFalse(away.enabled());
        assertFalse(away.blocks("game.fokus",700));
        assertTrue(away.save(true,600,720,APPS,500));
        state.pause(30);state.disable();
        assertTrue(away.blocks("game.fokus",600));
    }
    @Test public void overnightStartsAndEndsAtSpecifiedMinute(){
        assertTrue(away.save(true,1320,360,APPS,500));
        assertFalse(away.blocks("game.fokus",1319));
        assertTrue(away.blocks("game.fokus",1320));
        assertTrue(away.blocks("game.fokus",0));
        assertTrue(away.blocks("game.fokus",359));
        assertFalse(away.blocks("game.fokus",360));
    }
    @Test public void activeSessionRejectsEditsEvenFromAnOldScreen(){
        assertTrue(away.save(true,600,720,APPS,590));
        assertFalse(away.save(false,600,720,APPS,600));
        assertFalse(away.save(true,600,602,APPS,601));
        assertEquals(720,away.end());
        assertTrue(away.save(false,600,720,APPS,720));
        assertFalse(away.blocks("game.fokus",650));
    }
    @Test public void selectionIsStoredAndOtherAppsAreAllowed(){
        java.util.Set<String> draft=new java.util.HashSet<>(APPS);
        assertTrue(away.save(true,60,120,draft,75));draft.clear();
        assertTrue(new AwaySchedule(state.p).blocks("game.fokus",75));
        assertFalse(away.blocks("other.app",75));assertFalse(away.blocks(null,75));
    }
    @Test public void rejectsInvalidSchedulesWithoutSaving(){
        assertFalse(away.save(true,60,60,APPS,0));
        assertFalse(away.save(true,0,1440,APPS,0));
        assertFalse(away.save(true,10,20,java.util.Collections.emptySet(),0));
        assertFalse(away.enabled());
    }
}
