package id.jeda.kebun;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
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
    private TextView accessStatus,from,to;
    private ClockRing ring;
    private boolean locked, lastEnabled;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){refresh();handler.postDelayed(this,1000);}};
    private int[] colors;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(LinearLayout box,String value,int size,int color){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setLineSpacing(dp(2),1);
        v.setPadding(0,dp(4),0,dp(4));box.addView(v);return v;
    }
    private void gap(LinearLayout l,int n){l.addView(new View(this),1,dp(n));}
    private GradientDrawable surface(int fill,int radius,boolean stroke){
        GradientDrawable b=new GradientDrawable();b.setColor(fill);b.setCornerRadius(dp(radius));if(stroke)b.setStroke(dp(1),colors[6]);return b;
    }
    private LinearLayout card(LinearLayout parent){
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(16),dp(14),dp(16),dp(14));
        c.setBackground(surface(colors[5],20,true));parent.addView(c,-1,-2);gap(parent,12);return c;
    }
    private void pill(LinearLayout l,String title,boolean primary,Runnable f){
        if(l.getChildCount()>0)gap(l,8);
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTypeface(Typeface.create("sans-serif-medium",0));
        b.setTextColor(primary?colors[0]:colors[1]);b.setBackground(surface(primary?colors[2]:colors[4],15,false));
        b.setMinHeight(dp(48));b.setPadding(dp(10),dp(9),dp(10),dp(9));b.setOnClickListener(v->f.run());
        l.addView(b,-1,-2);
    }
    private TextView timeCard(LinearLayout parent,String caption,Runnable f){
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(16),dp(14),dp(16),dp(14));
        c.setBackground(surface(colors[5],20,true));
        text(c,caption.toUpperCase(Locale.ROOT),12,colors[3]);
        TextView value=text(c,"",24,colors[1]);value.setTypeface(Typeface.create("sans-serif-medium",0));
        if(!locked){c.setClickable(true);c.setOnClickListener(v->f.run());}
        parent.addView(c,new LinearLayout.LayoutParams(0,-2,1));
        return value;
    }
    // Cincin 24 jam: busur hijau menunjukkan rentang jeda dari jam mulai ke jam selesai.
    private final class ClockRing extends View{
        private final Paint track=new Paint(Paint.ANTI_ALIAS_FLAG),arc=new Paint(Paint.ANTI_ALIAS_FLAG),knob=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box=new RectF();
        ClockRing(Context c){
            super(c);
            track.setStyle(Paint.Style.STROKE);track.setStrokeWidth(dp(14));
            arc.setStyle(Paint.Style.STROKE);arc.setStrokeWidth(dp(14));arc.setStrokeCap(Paint.Cap.ROUND);
            knob.setStyle(Paint.Style.FILL);
        }
        @Override protected void onDraw(Canvas canvas){
            float inset=dp(20);
            box.set(inset,inset,getWidth()-inset,getHeight()-inset);
            track.setColor(colors[4]);canvas.drawArc(box,0,360,false,track);
            int span=((end-start)%1440+1440)%1440;
            arc.setColor(colors[2]);
            if(span>0)canvas.drawArc(box,start/1440f*360f-90f,span/1440f*360f,false,arc);
            float r=box.width()/2f,cx=box.centerX(),cy=box.centerY();
            knob.setColor(colors[2]);
            drawKnob(canvas,cx,cy,r,start);
            drawKnob(canvas,cx,cy,r,end);
        }
        private void drawKnob(Canvas canvas,float cx,float cy,float r,int minute){
            double a=Math.toRadians(minute/1440.0*360.0-90.0);
            canvas.drawCircle(cx+(float)(r*Math.cos(a)),cy+(float)(r*Math.sin(a)),dp(7),knob);
        }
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
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(16),dp(18),dp(28));scroll.addView(body);
        locked=schedule.active(AwaySchedule.now());lastEnabled=schedule.enabled();
        Set<String> shown=locked?schedule.apps():selected;

        TextView title=text(body,"Jam Bebas HP",28,colors[1]);title.setTypeface(Typeface.create("serif",Typeface.BOLD));
        TextView chip=new TextView(this);
        chip.setText(locked?"Sedang aktif":lastEnabled?"Terjadwal":"Belum aktif");chip.setTextSize(13);
        chip.setTypeface(Typeface.create("sans-serif-medium",0));
        chip.setTextColor(locked?colors[0]:colors[1]);chip.setBackground(surface(locked?colors[2]:colors[4],14,false));
        chip.setPadding(dp(12),dp(6),dp(12),dp(6));
        body.addView(chip,-2,-2);
        gap(body,8);
        text(body,locked?"Sedang aktif sampai "+AwaySchedule.hour(schedule.end()):lastEnabled?
            "Terjadwal setiap hari · "+AwaySchedule.hour(schedule.start())+" – "+AwaySchedule.hour(schedule.end()):"Belum ada jadwal aktif",16,colors[3]);

        gap(body,8);
        FrameLayout stage=new FrameLayout(this);
        ring=new ClockRing(this);
        stage.addView(ring,new FrameLayout.LayoutParams(dp(236),dp(236),Gravity.CENTER));
        LinearLayout center=new LinearLayout(this);center.setOrientation(LinearLayout.VERTICAL);center.setGravity(Gravity.CENTER);
        text(center,"Jendela jeda",13,colors[3]);
        TextView range=text(center,AwaySchedule.hour(start)+" – "+AwaySchedule.hour(end),24,colors[1]);
        range.setTypeface(Typeface.create("sans-serif-medium",0));
        stage.addView(center,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        body.addView(stage,-1,dp(260));

        LinearLayout times=new LinearLayout(this);times.setOrientation(LinearLayout.HORIZONTAL);body.addView(times,-1,-2);
        from=timeCard(times,"Mulai",()->pick(true));
        times.addView(new View(this),dp(10),1);
        to=timeCard(times,"Selesai",()->pick(false));
        times();
        gap(body,12);

        LinearLayout apps=card(body);
        text(apps,"APLIKASI YANG DIJEDA",12,colors[3]);
        List<String> names=new ArrayList<>();
        for(ResolveInfo i:choices)if(shown.contains(i.activityInfo.packageName))names.add(i.loadLabel(getPackageManager()).toString());
        text(apps,names.isEmpty()?"Belum ada aplikasi dipilih.":String.join(" · ",names),16,colors[1]);
        if(!locked)pill(apps,"Pilih aplikasi ("+selected.size()+")",false,this::pickApps);

        if(!locked){
            LinearLayout actions=card(body);
            pill(actions,lastEnabled?"Simpan perubahan":"Aktifkan jadwal",true,this::confirm);
            if(lastEnabled)pill(actions,"Matikan jadwal",false,()->save(false));
        }

        LinearLayout info=card(body);
        text(info,"CARA KERJA",12,colors[3]);
        text(info,"Jeda mengembalikanmu ke layar utama saat aplikasi pilihan dibuka pada jam ini. Setelah jadwal dimulai, daftar aplikasi dan jam selesai terkunci hingga waktunya habis.",15,colors[1]);
        if(locked)text(info,"Pengaturan jadwal terbuka lagi saat waktunya selesai.",14,colors[3]);

        LinearLayout access=card(body);
        text(access,"AKSESIBILITAS",12,colors[3]);
        accessStatus=text(access,"",15,colors[1]);updateAccessStatus();
        pill(access,"Atur izin aksesibilitas",false,()->{
            new AlertDialog.Builder(this).setTitle("Izinkan Jam Bebas HP")
                .setMessage("Jeda mencocokkan nama paket aplikasi di layar dengan pilihanmu dan kembali ke layar utama selama jadwal aktif. Daftar aplikasi tersimpan di HP.")
                .setPositiveButton("Buka setelan",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Batal",null).show();
        });

        LinearLayout homeCard=card(body);
        text(homeCard,"LAYAR UTAMA",12,colors[3]);
        text(homeCard,"Untuk menyembunyikan ikon selama jadwal, pilih Beranda Jeda sebagai aplikasi layar utama. Ikon muncul lagi saat jadwal berakhir.",15,colors[1]);
        pill(homeCard,"Pilih aplikasi layar utama",false,()->{
            try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(ActivityNotFoundException e){message("Buka Setelan Android → Aplikasi default → Aplikasi layar utama.");}
        });

        pill(body,"Kembali ke Jeda",false,this::finish);
        setContentView(scroll);
    }
    private void updateAccessStatus(){
        accessStatus.setText(GardenActivity.serviceEnabled(this)?"Aksesibilitas Jeda aktif.":"Aktifkan aksesibilitas agar aplikasi yang dibuka bisa dialihkan.");
    }
    private void refresh(){if(locked!=schedule.active(AwaySchedule.now()) || lastEnabled!=schedule.enabled())render();}
    private void times(){
        if(from==null||to==null)return;
        from.setText(AwaySchedule.hour(start));
        to.setText(AwaySchedule.hour(end)+(end<start?" (esok hari)":""));
        if(ring!=null)ring.invalidate();
    }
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
