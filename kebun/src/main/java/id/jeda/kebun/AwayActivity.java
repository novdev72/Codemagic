package id.jeda.kebun;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class AwayActivity extends Activity {
    private AwaySchedule schedule;
    private int start,end;
    private final Set<String> selected=new HashSet<>();
    private List<ResolveInfo> choices;
    private LinearLayout form;
    private TextView accessStatus;
    private Button from,to;
    private boolean locked, lastEnabled;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){refresh();handler.postDelayed(this,1000);}};
    private int[] colors;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(LinearLayout box,String value,int size){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(colors[1]);v.setPadding(0,dp(6),0,dp(6));box.addView(v);return v;
    }
    private Button button(LinearLayout box,String title,Runnable fn){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(v->fn.run());box.addView(b,-1,-2);return b;
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);colors=CompanionPalette.apply(this,CompanionPalette.active(this));
        schedule=new AwaySchedule(new GardenState(this).p);
        start=schedule.start();end=schedule.end();selected.addAll(schedule.apps());
        if(saved!=null){start=saved.getInt("start",start);end=saved.getInt("end",end);
            if(saved.containsKey("apps")){selected.clear();selected.addAll(saved.getStringArrayList("apps"));}}
        choices=PhoneApps.launchable(this);
        Set<String> excluded=PhoneApps.protectedPackages(this);
        Set<String> seen=new HashSet<>();
        choices.removeIf(info->excluded.contains(info.activityInfo.packageName)||!seen.add(info.activityInfo.packageName));
        selected.retainAll(seen);
        render();
    }
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("start",start);b.putInt("end",end);b.putStringArrayList("apps",new ArrayList<>(selected));}
    @Override public void onResume(){super.onResume();updateAccessStatus();handler.post(tick);}
    @Override public void onPause(){handler.removeCallbacks(tick);super.onPause();}
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(colors[0]);scroll.setFitsSystemWindows(true);
        LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(18),dp(16),dp(18),dp(24));scroll.addView(body);
        text(body,"Jam Bebas HP",28);
        locked=schedule.active(AwaySchedule.now());lastEnabled=schedule.enabled();
        text(body,locked?"Sedang aktif sampai "+AwaySchedule.hour(schedule.end()):lastEnabled?
            "Terjadwal setiap hari · "+AwaySchedule.hour(schedule.start())+" – "+AwaySchedule.hour(schedule.end()):"Belum ada jadwal aktif",18);
        if(locked){
            text(body,"Pengaturan jadwal terbuka lagi saat waktunya selesai.",15);
            for(ResolveInfo i:choices)if(schedule.apps().contains(i.activityInfo.packageName))
                text(body,i.loadLabel(getPackageManager()).toString(),16);
        }else{
            form=new LinearLayout(this);form.setOrientation(1);body.addView(form);
            from=button(form,"",()->pick(true));to=button(form,"",()->pick(false));times();
            button(form,"Pilih aplikasi ("+selected.size()+")",this::pickApps);
            button(form,lastEnabled?"Simpan perubahan":"Aktifkan jadwal",this::confirm);
            if(lastEnabled)button(form,"Matikan jadwal",()->save(false));
        }
        text(body,"Jeda mengembalikanmu ke layar utama saat aplikasi pilihan dibuka pada jam ini. Setelah jadwal dimulai, daftar aplikasi dan jam selesai terkunci hingga waktunya habis.",15);
        accessStatus=text(body,"",15);updateAccessStatus();
        button(body,"Atur izin aksesibilitas",()->new AlertDialog.Builder(this).setTitle("Izinkan Jam Bebas HP")
                .setMessage("Jeda mencocokkan nama paket aplikasi di layar dengan pilihanmu dan kembali ke layar utama selama jadwal aktif. Daftar aplikasi tersimpan di HP.")
                .setPositiveButton("Buka setelan",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Batal",null).show());
        text(body,"Untuk menyembunyikan ikon selama jadwal, pilih Beranda Jeda sebagai aplikasi layar utama. Ikon muncul lagi saat jadwal berakhir.",15);
        button(body,"Pilih aplikasi layar utama",()->{
            try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(ActivityNotFoundException e){message("Buka Setelan Android → Aplikasi default → Aplikasi layar utama.");}
        });
        button(body,"Kembali ke Jeda",this::finish);
        setContentView(scroll);
    }
    private void updateAccessStatus(){
        accessStatus.setText(GardenActivity.serviceEnabled(this)?"Aksesibilitas Jeda aktif.":"Aktifkan aksesibilitas agar aplikasi yang dibuka bisa dialihkan.");
    }
    private void refresh(){if(locked!=schedule.active(AwaySchedule.now()) || lastEnabled!=schedule.enabled())render();}
    private void times(){from.setText("Mulai · "+AwaySchedule.hour(start));to.setText("Selesai · "+AwaySchedule.hour(end)+(end<start?" (esok hari)":""));}
    private void pick(boolean isStart){
        int v=isStart?start:end;
        new TimePickerDialog(this,(p,h,m)->{if(isStart)start=h*60+m;else end=h*60+m;times();},v/60,v%60,true).show();
    }
    private void pickApps(){
        CharSequence[] labels=new CharSequence[choices.size()];boolean[] check=new boolean[labels.length];
        Set<String> pending=new HashSet<>(selected);
        for(int i=0;i<labels.length;i++){ResolveInfo r=choices.get(i);labels[i]=r.loadLabel(getPackageManager());check[i]=pending.contains(r.activityInfo.packageName);}
        new AlertDialog.Builder(this).setTitle("Aplikasi yang dijeda").setMultiChoiceItems(labels,check,(d,i,on)->{
            String pkg=choices.get(i).activityInfo.packageName;if(on)pending.add(pkg);else pending.remove(pkg);
        }).setPositiveButton("Pilih",(d,w)->{selected.clear();selected.addAll(pending);render();}).setNegativeButton("Batal",null).show();
    }
    private void confirm(){
        if(start==end || selected.isEmpty()){message("Pilih minimal satu aplikasi dan gunakan jam mulai dan selesai yang berbeda.");return;}
        if(!GardenActivity.serviceEnabled(this)){message("Aktifkan layanan Jeda melalui tombol Atur izin aksesibilitas terlebih dahulu.");return;}
        new AlertDialog.Builder(this).setTitle("Aktifkan Jam Bebas HP?")
                .setMessage(selected.size()+" aplikasi akan dijeda setiap hari pukul "+AwaySchedule.hour(start)+"–"+AwaySchedule.hour(end)+". Saat jadwal aktif, perubahan baru bisa dilakukan setelah pukul "+AwaySchedule.hour(end)+".")
                .setNegativeButton("Batal",null).setPositiveButton("Aktifkan",(d,w)->save(true)).show();
    }
    private void save(boolean on){
        if(!schedule.save(on,start,end,selected,AwaySchedule.now()))message("Jadwal sedang aktif atau pilihan belum lengkap.");
        render();
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
