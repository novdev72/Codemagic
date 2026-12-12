package id.jeda.kebun;

import android.content.Context;
import android.content.SharedPreferences;
import id.jeda.fokus.FocusWindow;
import java.time.LocalDate;
import java.util.Calendar;

final class GardenState {
    final SharedPreferences p;
    static final String[] GOALS={"Tidur lebih teratur","Lebih fokus","Istirahat mental"};
    GardenState(Context c) { this(c.getSharedPreferences("garden",Context.MODE_PRIVATE)); }
    GardenState(SharedPreferences prefs){p=prefs;}
    int goal(){return p.getInt("goal",1);}
    boolean selected(Feed f){return p.getBoolean("app."+f.name(), f==Feed.INSTAGRAM);}
    boolean any(){for(Feed f:Feed.values()) if(selected(f)) return true; return false;}
    String timing(){return p.getString("timing","timer");}
    boolean reduce(){return p.getBoolean("reduce",false);}
    int budget(){return p.getInt("budget",10);}
    boolean on(){return p.getBoolean("on",false);}
    long end(){return p.getLong("end",0);}
    long paused(){return p.getLong("pause",0);}
    int startMinute(){return p.getInt("from",1320);}
    int endMinute(){return p.getInt("to",420);}
    static String date(){return LocalDate.now().toString();}
    void put(String k,boolean v){p.edit().putBoolean(k,v).apply();}
    void put(String k,int v){p.edit().putInt(k,v).apply();}
    void put(String k,String v){p.edit().putString(k,v).apply();}
    void activate(){
        reconcile();
        p.edit().remove("completedAt").putBoolean("on",true).putLong("pause",0).putLong("end",System.currentTimeMillis()+p.getInt("duration",25)*60000L).apply();
    }
    void disable(){reconcile();p.edit().putBoolean("on",false).putLong("pause",0).remove("end").apply();}
    void pause(int minutes){p.edit().putLong("pause",minutes==0?0:System.currentTimeMillis()+minutes*60000L).apply();}
    void reconcile(){
        if(on() && timing().equals("timer") && end()>0 && end()<=System.currentTimeMillis()){
            String day=java.time.Instant.ofEpochMilli(end()).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString();
            String key="sessions."+day;
            p.edit().putInt(key,p.getInt(key,0)+1).putLong("completedAt",end()).putBoolean("on",false).remove("end").remove("pause").apply();
        }
    }
    boolean active(){
        Calendar c=Calendar.getInstance();
        return p.getBoolean("consent",false) && FocusWindow.active(on(),timing(),System.currentTimeMillis(),paused(),end(),
            c.get(Calendar.HOUR_OF_DAY)*60+c.get(Calendar.MINUTE),startMinute(),endMinute());
    }
    long usage(Feed f,String day){return p.getLong("ms."+day+"."+f.name(),0);}
    void addUsage(Feed f,String day,long amount){p.edit().putLong("ms."+day+"."+f.name(),usage(f,day)+amount).apply();}
    void markNight(){
        if(goal()!=0 || !timing().equals("schedule"))return;
        java.time.LocalDateTime now=java.time.LocalDateTime.now();
        int minute=now.getHour()*60+now.getMinute();
        LocalDate day=now.toLocalDate();
        if(startMinute()>endMinute() && minute<endMinute())day=day.minusDays(1);
        String key="night."+day;
        if(!p.contains(key))put(key,true);
    }
    void redirected(){String key="redirect."+date();p.edit().putInt(key,p.getInt(key,0)+1).apply();}
}
