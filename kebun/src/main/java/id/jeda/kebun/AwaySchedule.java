package id.jeda.kebun;

import android.content.SharedPreferences;
import id.jeda.fokus.FocusWindow;
import java.time.LocalTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class AwaySchedule {
    static final String PREFIX="away.";
    final SharedPreferences prefs;
    AwaySchedule(SharedPreferences prefs){this.prefs=prefs;}
    boolean enabled(){return prefs.getBoolean("away.enabled",false);}
    int start(){return prefs.getInt("away.start",22*60);}
    int end(){return prefs.getInt("away.end",6*60);}
    Set<String> apps(){return prefs.getStringSet("away.apps",Collections.emptySet());}
    static String hour(int value){return String.format(Locale.ROOT,"%02d.%02d",value/60,value%60);}
    static int now(){return LocalTime.now().toSecondOfDay()/60;}
    boolean active(int minute){return enabled() && !apps().isEmpty() && FocusWindow.contains(minute,start(),end());}
    boolean blocks(String pkg,int minute){return pkg!=null && active(minute) && apps().contains(pkg);}
    boolean save(boolean on,int start,int end,Set<String> apps,int minute){
        if(active(minute) || start<0 || start>=1440 || end<0 || end>=1440 || on && (start==end || apps.isEmpty()))return false;
        prefs.edit().putBoolean("away.enabled",on).putInt("away.start",start).putInt("away.end",end)
                .putStringSet("away.apps",new HashSet<>(apps)).apply();
        return true;
    }
}
