package id.jeda.kebun;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class GardenHome extends Activity {
    private AwaySchedule schedule;
    private Set<String> protectedApps;
    private List<ResolveInfo> installed=Collections.emptyList();
    private final List<ResolveInfo> visible=new ArrayList<>();
    private BaseAdapter adapter;
    private EditText search;
    private TextView status;
    private boolean locked;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){
        if(locked!=schedule.active(AwaySchedule.now()))filter();
        handler.postDelayed(this,1000);
    }};
    private int[] colors;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);colors=CompanionPalette.apply(this,CompanionPalette.active(this));schedule=new AwaySchedule(new GardenState(this).p);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setFitsSystemWindows(true);
        root.setPadding(dp(18),dp(16),dp(18),0);root.setBackgroundColor(colors[0]);
        TextView title=new TextView(this);title.setText("Beranda Jeda");title.setTextSize(28);title.setTextColor(colors[1]);root.addView(title);
        status=new TextView(this);root.addView(status);
        search=new EditText(this);search.setHint("Cari aplikasi");search.setSingleLine(true);root.addView(search);
        root.setFocusableInTouchMode(true);root.requestFocus();
        ListView list=new ListView(this);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        adapter=new BaseAdapter(){
            public int getCount(){return visible.size();}
            public ResolveInfo getItem(int i){return visible.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                TextView item=recycled==null?new TextView(GardenHome.this):(TextView)recycled;
                ResolveInfo info=getItem(i);item.setText(info.loadLabel(getPackageManager()));item.setGravity(Gravity.CENTER_VERTICAL);
                item.setTextColor(colors[1]);item.setTextSize(17);item.setMinimumHeight(dp(56));
                android.graphics.drawable.Drawable icon=info.loadIcon(getPackageManager());icon.setBounds(0,0,dp(32),dp(32));
                item.setCompoundDrawablesRelative(icon,null,null,null);item.setCompoundDrawablePadding(dp(14));return item;
            }
        };
        list.setAdapter(adapter);list.setOnItemClickListener((p,v,i,id)->{
            ResolveInfo app=visible.get(i);
            if(hidden(app)){filter();return;}
            Intent launch=Intent.makeMainActivity(new ComponentName(app.activityInfo.packageName,app.activityInfo.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            try{startActivity(launch);}catch(ActivityNotFoundException|SecurityException error){reload();}
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence t,int s,int c,int a){}
            public void onTextChanged(CharSequence t,int s,int before,int count){filter();}
            public void afterTextChanged(Editable e){}
        });
    }
    private boolean hidden(ResolveInfo app){
        String pkg=app.activityInfo.packageName;
        return !protectedApps.contains(pkg) && schedule.blocks(pkg,AwaySchedule.now());
    }
    private void reload(){installed=PhoneApps.launchable(this);protectedApps=PhoneApps.protectedPackages(this);filter();}
    private void filter(){
        locked=schedule.active(AwaySchedule.now());
        status.setText(locked?"Jam Bebas HP sampai "+AwaySchedule.hour(schedule.end()):"");
        status.setVisibility(locked?View.VISIBLE:View.GONE);
        String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for(ResolveInfo info:installed){
            if(hidden(info))continue;
            if(query.isEmpty() || info.loadLabel(getPackageManager()).toString().toLowerCase(Locale.ROOT).contains(query))visible.add(info);
        }
        adapter.notifyDataSetChanged();
    }
    @Override public void onResume(){super.onResume();reload();handler.post(tick);}
    @Override public void onPause(){handler.removeCallbacks(tick);super.onPause();}
    @Override public void onBackPressed(){if(search.length()>0)search.setText("");}
}
