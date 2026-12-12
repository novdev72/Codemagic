package id.jeda.kebun;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class GardenActivity extends Activity {
    private int PAPER, INK, GREEN, MUTE, WASH, WHITE, BORDER;
    private android.widget.ProgressBar dayBar;
    private static final String[] TAB={"Beranda","Aturan","Progres"};
    private boolean returningHome=true;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private GardenState s;
    private BillingManager billing;
    private boolean paid;
    private long paidUntil;
    private void refreshThemes(){
        paid=EntitlementClient.active(this);
        paidUntil=getSharedPreferences("themeBilling",0).getLong("themeUntil",0);
        draw();
    }
    private String theme(){
        return BuildConfig.DEBUG || paid && System.currentTimeMillis()<paidUntil ? s.p.getString("theme","Kebun") : "Kebun";
    }
    private static final String[] NAMES = {"Kebun", "Aira", "Mira", "Ranu", "Sena", "Luma", "Orion"};
    private static final String[] LABELS = {"Kebun · Gratis", "Aira · Anime cewek", "Mira · Anime cewek", "Ranu · Doujin cowok", "Sena · Doujin cowok", "Luma · AI", "Orion · AI"};
    private static final int[][] ART = {
        {R.drawable.owl, R.drawable.turtle, R.drawable.finch, R.drawable.squirrel, R.drawable.fox, R.drawable.finch},
        {R.drawable.aira_home, R.drawable.aira_pause, R.drawable.aira_progress, R.drawable.aira_home_1, R.drawable.aira_pause_1, R.drawable.aira_progress_1, R.drawable.aira_home_2, R.drawable.aira_pause_2, R.drawable.aira_progress_2},
        {R.drawable.mira_home, R.drawable.mira_pause, R.drawable.mira_progress},
        {R.drawable.ranu_home, R.drawable.ranu_pause, R.drawable.ranu_progress, R.drawable.ranu_home_1, R.drawable.ranu_pause_1, R.drawable.ranu_progress_1, R.drawable.ranu_home_2, R.drawable.ranu_pause_2, R.drawable.ranu_progress_2},
        {R.drawable.sena_home, R.drawable.sena_pause, R.drawable.sena_progress},
        {R.drawable.luma_home, R.drawable.luma_pause, R.drawable.luma_progress},
        {R.drawable.orion_home, R.drawable.orion_pause, R.drawable.orion_progress}
    };
    private int picture(String name,int pose){
        int index=java.util.Arrays.asList(NAMES).indexOf(name);
        int[] art = ART[Math.max(index,0)];
        int variant = Math.floorMod(s.p.getInt("turn."+name+"."+pose,0),art.length / 3);
        return art[variant * 3 + pose];
    }
    private void themes(){
        String price=BuildConfig.DEBUG ? null : billing.price("monthly");
        
        new AlertDialog.Builder(this).setTitle("Tema pendamping").setItems(LABELS,(d,index)->{
            String name=NAMES[index];
            LinearLayout panel=col();pad(panel,20,12);
            art(panel,picture(name,0),-1,220,false);
            boolean unlocked=BuildConfig.DEBUG || index==0 || EntitlementClient.active(this);
            String detail=index==0?"Tema gratis":BuildConfig.DEBUG?"Tema terbuka di versi uji coba":unlocked?"Termasuk dalam langgananmu":
                "Satu langganan untuk semua tema karakter. "+(price==null?"Harga Google Play belum tersedia.":price+" per bulan, diperpanjang otomatis. Batalkan melalui Google Play.");
            panel.setBackgroundColor(WHITE);label(panel,detail,16,INK,false);
            AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(name).setView(panel)
                .setPositiveButton(unlocked?"Pakai tema":"Berlangganan",(a,b)->{
                    if(unlocked){s.p.edit().putString("theme",name).apply();refreshThemes();}
                    else billing.purchase("monthly");
                }).setNegativeButton("Tutup",null);
            if(!BuildConfig.DEBUG) builder.setNeutralButton("Pulihkan",(a,b)->billing.restore(true));
            AlertDialog dialog=builder.show();
            dialog.getButton(-1).setEnabled(unlocked || billing.ready("monthly"));
        }).show();
    }
    @Override protected void onDestroy(){if(billing!=null)billing.close();super.onDestroy();}
    private int tab, step=-1, goal, duration, from, to, budget;
    private boolean reduce;
    private boolean animateNext=true;
    private boolean settingsOpen;
    private TextView dayPct;
    private final java.util.List<android.animation.Animator> loops=new java.util.ArrayList<>();
    private boolean[] enabled=new boolean[Feed.values().length];
    private String timing;
    private LinearLayout root,body;
    private ScrollView scroll;
    private TextView clockText, dayText;
    private static final int NOTIFICATION_REQUEST = 24;
    private String statusToken="";
    private final Runnable tick=new Runnable(){public void run(){
        if(paid && System.currentTimeMillis()>=paidUntil){refreshThemes();}
        if(step<0 && tab==0){
            s.reconcile();
            if(!statusToken.equals(stateToken()))draw();else if(clockText!=null)clockText.setText(headline());
        }
        if(dayText!=null)updateDayTime();
        handler.postDelayed(this,1000-System.currentTimeMillis()%1000);
    }};
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved); s=new GardenState(this); if(!BuildConfig.DEBUG) billing=new BillingManager(this,new BillingManager.Listener(){
            public void changed(){refreshThemes();}
            public void message(String text){notice(text);}
        }); readDraft(); step=s.p.getBoolean("setup",false)?-1:0;
        if(saved!=null){
            step=saved.getInt("step",step);tab=saved.getInt("tab");goal=saved.getInt("goal");reduce=saved.getBoolean("reduce");
            budget=saved.getInt("budget");from=saved.getInt("from");to=saved.getInt("to");duration=saved.getInt("duration");timing=saved.getString("timing","timer");
            if(saved.getBooleanArray("apps")!=null)enabled=saved.getBooleanArray("apps");
        }
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        draw();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("step",step);b.putInt("tab",tab);b.putInt("goal",goal);b.putInt("budget",budget);b.putInt("from",from);b.putInt("to",to);b.putBoolean("reduce",reduce);b.putInt("duration",duration);b.putString("timing",timing);b.putBooleanArray("apps",enabled);}
    @Override protected void onResume(){super.onResume();returningHome=true;if(billing!=null)billing.connect();refreshThemes();if(s!=null){s.reconcile();if(s.p.getBoolean(DayNotification.ENABLED,false))DayNotification.sync(this);draw();}handler.removeCallbacks(tick);handler.post(tick);}
    @Override protected void onPause(){if(tab==0 && step<0)s.p.edit().putLong("lastHome",System.currentTimeMillis()).apply();handler.removeCallbacks(tick);super.onPause();}
    @Override public void onBackPressed(){
        if(step<0 && settingsOpen){settingsOpen=false;draw();return;}
        if(step>0){step--;draw();}else if(step==0 && s.p.getBoolean("setup",false)){step=-1;draw();}
        else if(step<0 && tab!=0){tab=0;draw();}else super.onBackPressed();
    }
    private void readDraft(){
        goal=s.goal();reduce=s.reduce();timing=s.timing();budget=s.budget();duration=s.p.getInt("duration",25);from=s.startMinute();to=s.endMinute();
        for(Feed f:Feed.values())enabled[f.ordinal()]=s.selected(f);
    }
    private int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    private GradientDrawable surface(int fill,int radius,boolean stroke){
        GradientDrawable b=new GradientDrawable();b.setColor(fill);b.setCornerRadius(dp(radius));if(stroke)b.setStroke(dp(1),BORDER);return b;
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    private void gap(LinearLayout l,int n){l.addView(new View(this),1,dp(n));}
    private TextView label(LinearLayout l,String value,int size,int color,boolean title){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create(title?"serif":"sans-serif",title?Typeface.BOLD:Typeface.NORMAL));t.setLineSpacing(dp(2),1);l.addView(t);return t;
    }
    private ImageView art(LinearLayout l,int resource,int width,int height,boolean wide){
        ImageView i=new ImageView(this);i.setImageResource(resource);
        i.setScaleType(wide?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        i.setBackgroundColor(android.graphics.Color.TRANSPARENT);i.setClipToOutline(true);l.addView(i,width<0?-1:dp(width),dp(height));return i;
    }
    private Button button(String title,int fill,int fg,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTypeface(Typeface.create("sans-serif-medium",0));b.setTextColor(fg);
        b.setBackground(surface(fill,15,fill!=GREEN));b.setMinimumHeight(dp(48));b.setMinHeight(dp(48));pad(b,10,9);b.setOnClickListener(v->action.run());
        b.setOnTouchListener((v,e)->{int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN)v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();return false;});
        return b;
    }
    private void action(LinearLayout l,String title,boolean primary,Runnable f){gap(l,7);l.addView(button(title,primary?GREEN:WHITE,primary?PAPER:INK,f),-1,-2);}
    private void choice(LinearLayout l,String title,boolean picked,Runnable f){
        Button b=button(picked?"✓  "+title:title,picked?WASH:WHITE,INK,f);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setSelected(picked);pad(b,16,10);gap(l,6);l.addView(b,-1,-2);
    }
    private LinearLayout card(){LinearLayout c=col();pad(c,17,16);c.setBackground(surface(WHITE,20,true));body.addView(c,-1,-2);return c;}
    private void companion(int img,String title,String line){
        LinearLayout r=row();body.addView(r,-1,-2);art(r,img,112,112,false);
        LinearLayout copy=col();pad(copy,12,0);r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));label(copy,title,23,INK,true);label(copy,line,14,MUTE,false);gap(body,12);
    }
    private void draw(){
        for(android.animation.Animator a:loops)a.cancel();loops.clear();
        int[] colors=CompanionPalette.apply(this,theme());
        PAPER=colors[0]; INK=colors[1]; GREEN=colors[2]; MUTE=colors[3]; WASH=colors[4]; WHITE=colors[5]; BORDER=colors[6];
        root=col();root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((view,i)->{view.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout header=row();pad(header,16,7);root.addView(header,-1,-2);art(header,R.drawable.leaficon,36,36,false);
        TextView brand=label(header,"jeda",21,INK,true);brand.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        if(step<0){
            if(settingsOpen)header.addView(button("Kembali",WASH,INK,()->{settingsOpen=false;draw();}));
            else{header.addView(button(theme()+" ▾",WASH,INK,this::themes));header.addView(button("Setelan",WHITE,INK,()->{settingsOpen=true;draw();}));}
        }
        scroll=new ScrollView(this);body=col();pad(body,18,12);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        clockText=null;dayText=null;dayPct=null;dayBar=null;
        if(step>=0)wizard();else if(settingsOpen)settingsPage();else{
            if(tab==0)home();else if(tab==1)rules();else progress();
            LinearLayout nav=row();pad(nav,6,6);nav.setBackground(surface(WHITE,28,true));nav.setElevation(dp(8));
            LinearLayout.LayoutParams navLp=new LinearLayout.LayoutParams(-1,-2);navLp.setMargins(dp(14),0,dp(14),dp(12));root.addView(nav,navLp);
            for(int k=0;k<TAB.length;k++){final int i=k;Button b=button(TAB[k],WHITE,INK,()->{
                if(tab!=i && tab==0)s.p.edit().putLong("lastHome",System.currentTimeMillis()).apply();
                if(i==0 && tab!=0)returningHome=true;
                tab=i;animateNext=true;draw();
            });b.setBackground(surface(k==tab?WASH:WHITE,22,false));b.setMinHeight(dp(46));b.setMinimumHeight(dp(46));b.setSelected(k==tab);nav.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
        }
        if(animateNext){enterStagger(body);animateNext=false;}
        setContentView(root);root.requestApplyInsets();
    }
    private void wizard(){
        label(body,"Langkah "+(step+1)+" dari 4",13,MUTE,false);gap(body,8);
        if(step==0){
            art(body,picture(theme(),0),-1,125,false);gap(body,14);
            label(body,"Apa yang ingin kamu jaga?",28,INK,true);
            label(body,"Pilih tujuan awal. Kamu bisa mengubahnya kapan saja.",15,MUTE,false);
            for(int i=0;i<3;i++){final int g=i;choice(body,GardenState.GOALS[i],goal==i,()->{goal=g; if(!s.p.getBoolean("setup",false))timing=g==0?"schedule":"timer";draw();});}
        }else if(step==1){
            companion(picture(theme(),0),GardenState.GOALS[goal],"Tentukan seberapa banyak ruang untuk scrolling.");
            choice(body,"Kurangi bertahap",reduce,()->{reduce=true;draw();});choice(body,"Berhenti selama aturan aktif",!reduce,()->{reduce=false;draw();});gap(body,12);
            label(body,reduce?"Setiap feed punya jatah menit per hari. Setelah habis, Jeda mengarahkanmu ke tab tujuan.":"Jeda langsung mengarahkanmu setiap kali feed pilihan dibuka selama aturan aktif.",15,MUTE,false);
            if(reduce)action(body,"Batas per feed · "+budget+" menit",false,()->pickNumber("Jatah per feed per hari",budget,1,180,n->{budget=n;draw();}));
        }else if(step==2){
            companion(picture(theme(),0),"Pilih arahmu","Tandai feed yang ingin diberi batas.");
            for(Feed f:Feed.values())choice(body,f.app+"  ·  "+f.source+" → "+f.target,enabled[f.ordinal()],()->{enabled[f.ordinal()]=!enabled[f.ordinal()];draw();});
        }else{
            companion(picture(theme(),0),"Kapan Jeda aktif?","Aturan mulai bekerja setelah kamu mengaktifkannya di Beranda.");
            choice(body,"Sesi manual",timing.equals("timer"),()->{timing="timer";draw();});
            choice(body,"Jadwal harian",timing.equals("schedule"),()->{timing="schedule";draw();});
            choice(body,"Sepanjang hari",timing.equals("always"),()->{timing="always";draw();});
            if(timing.equals("timer"))action(body,"Durasi sesi · "+duration+" menit",false,()->pickNumber("Durasi sesi",duration,1,240,n->{duration=n;draw();}));
            if(timing.equals("schedule")){
                action(body,"Mulai · "+hm(from),false,()->pickTime(from,n->{from=n;draw();}));
                action(body,"Selesai · "+hm(to),false,()->pickTime(to,n->{to=n;draw();}));
            }
            if(s.on())label(body,"Menyimpan perubahan akan mengakhiri sesi saat ini.",14,MUTE,false);
            gap(body,12);label(body,GardenState.GOALS[goal]+"  ·  "+(reduce?budget+" menit per feed":"Berhenti scrolling"),15,INK,true);
        }
        gap(body,12);action(body,step==3?"Simpan pengaturan":"Lanjut",true,()->{
            if(step==2){boolean any=false;for(boolean a:enabled)any|=a;if(!any){notice("Pilih minimal satu feed.");return;}}
            if(step<3){step++;draw();return;}
            if(timing.equals("schedule") && from==to){notice("Jam mulai dan selesai harus berbeda.");return;}
            if(s.on())s.disable();
            SharedPreferences.Editor e=s.p.edit().putBoolean("setup",true).putInt("goal",goal).putBoolean("reduce",reduce).putString("timing",timing)
                .putInt("budget",budget).putInt("duration",duration).putInt("from",from).putInt("to",to);
            for(Feed f:Feed.values())e.putBoolean("app."+f.name(),enabled[f.ordinal()]);e.apply();step=-1;tab=0;draw();
        });
        if(step>0)action(body,"Kembali",false,()->{step--;draw();});
    }
    private interface NumberChoice {void accept(int number);}
    private void pickNumber(String title,int selected,int min,int max,NumberChoice choice){
        NumberPicker p=new NumberPicker(this);p.setMinValue(min);p.setMaxValue(max);p.setValue(selected);p.setWrapSelectorWheel(false);
        new AlertDialog.Builder(this).setTitle(title).setView(p).setPositiveButton("Simpan",(d,w)->{p.clearFocus();choice.accept(p.getValue());}).setNegativeButton("Batal",null).show();
    }
    private void pickTime(int current,NumberChoice c){new TimePickerDialog(this,(v,h,m)->c.accept(60*h+m),current/60,current%60,true).show();}
    static boolean serviceEnabled(Context context){
        AccessibilityManager am=context.getSystemService(AccessibilityManager.class);
        for(AccessibilityServiceInfo info:am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
            ServiceInfo si=info.getResolveInfo().serviceInfo;if(context.getPackageName().equals(si.packageName) && GardenService.class.getName().equals(si.name))return true;
        }return false;
    }
    private boolean ready(){return s.p.getBoolean("consent",false) && serviceEnabled(this);}
    private String stateToken(){return ready()+"/"+s.on()+"/"+(s.paused()>System.currentTimeMillis())+"/"+s.active();}
    private String headline(){
        if(!s.on())return s.timing().equals("timer")?s.p.getInt("duration",25)+" menit":"Siap saat kamu mau";
        if(!ready())return "Izin diperlukan";
        long now=System.currentTimeMillis();
        if(s.paused()>now)return "Jeda "+minutes(s.paused()-now)+" menit lagi";
        if(s.timing().equals("timer"))return minutes(s.end()-now)+" menit lagi";
        if(!s.active())return "Mulai pukul "+hm(s.startMinute());
        return s.timing().equals("schedule")?"Hingga "+hm(s.endMinute()):"Sepanjang hari";
    }
    private long minutes(long ms){return Math.max(0,(ms+59999)/60000);}
    private String hm(int m){return String.format(Locale.ROOT,"%02d.%02d",m/60,m%60);}
    private void home(){
        statusToken=stateToken();
        String name=theme();
        boolean pause=s.on() && s.paused()>System.currentTimeMillis();
        int pose=pause?1:(!s.on() && System.currentTimeMillis()-s.p.getLong("completedAt",0)<1800000L ? 2:0);
        int turn=rememberGreeting(name,pose);
        LinearLayout c=col();c.setGravity(Gravity.CENTER_HORIZONTAL);pad(c,18,20);c.setBackground(surface(WASH,28,false));body.addView(c,-1,-2);
        TextView kicker=label(c,name.toUpperCase(Locale.ROOT),12,MUTE,false);kicker.setLetterSpacing(0.14f);kicker.setGravity(Gravity.CENTER);
        FrameLayout stage=new FrameLayout(this);
        c.addView(stage,dp(260),dp(264));
        int clear=WHITE&0x00ffffff;
        View glow=new View(this);
        GradientDrawable gl=new GradientDrawable();gl.setShape(GradientDrawable.OVAL);gl.setGradientType(GradientDrawable.RADIAL_GRADIENT);gl.setGradientRadius(dp(125));
        gl.setColors(new int[]{clear|0xD9000000,clear});glow.setBackground(gl);
        stage.addView(glow,new FrameLayout.LayoutParams(dp(250),dp(250),Gravity.CENTER));
        int[] sparkX={24,212,196}, sparkY={60,26,150};
        for(int i=0;i<3;i++){
            View spark=new View(this);GradientDrawable sd=new GradientDrawable();sd.setShape(GradientDrawable.OVAL);sd.setColor(WHITE);spark.setBackground(sd);
            FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(7),dp(7),Gravity.TOP|Gravity.START);sp.leftMargin=dp(sparkX[i]);sp.topMargin=dp(sparkY[i]);
            stage.addView(spark,sp);drift(spark,i*700L);
        }
        ImageView hero=new ImageView(this);hero.setImageResource(picture(name,pose));hero.setScaleType(ImageView.ScaleType.FIT_CENTER);
        hero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        boolean animal=name.equals("Kebun");
        stage.addView(hero,new FrameLayout.LayoutParams(dp(animal?236:250),dp(animal?236:262),Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM));breathe(hero);
        View fade=new View(this);fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{WASH&0x00ffffff,WASH}));
        stage.addView(fade,new FrameLayout.LayoutParams(-1,dp(96),Gravity.BOTTOM));
        TextView head=label(c,dialogue(name,pose,turn),25,INK,true);head.setGravity(Gravity.CENTER);
        clockText=label(c,headline(),15,MUTE,false);clockText.setGravity(Gravity.CENTER);
        java.util.ArrayList<String> names=new java.util.ArrayList<>();
        for(Feed f:Feed.values())if(s.selected(f))names.add(f.app+" "+f.source);
        if(names.isEmpty())names.add("Pilih feed di tab Aturan");
        gap(c,12);chipRows(c,names);gap(c,16);
        if(!s.on() || !ready())action(c,ready()?(s.timing().equals("timer")?"Mulai fokus "+s.p.getInt("duration",25)+" menit":"Aktifkan aturan"):"Siapkan izin aksesibilitas",true,()->{
            if(!ready()){permission();return;}if(!s.any()){tab=1;draw();return;}s.activate();draw();
        });
        else if(pause)action(c,"Lanjutkan sekarang",true,()->{s.pause(0);draw();});
        else if(s.active()){
            action(c,"Jeda 5 menit",true,()->{s.pause(5);draw();});
            action(c,"Pilih durasi jeda",false,()->pickNumber("Jeda berapa menit?",5,1,60,n->{s.pause(n);draw();}));
        }
        if(s.on())action(c,"Nonaktifkan",false,()->{s.disable();draw();});
        gap(body,14);
        dayCard();gap(body,14);
        AwaySchedule away=new AwaySchedule(s.p);
        LinearLayout awayCard=card();
        label(awayCard,"Jam Bebas HP",21,INK,true);
        label(awayCard,away.enabled()?"Setiap hari · "+AwaySchedule.hour(away.start())+" – "+AwaySchedule.hour(away.end()):"Tentukan kapan aplikasi pilihanmu beristirahat.",14,MUTE,false);
        action(awayCard,away.enabled()?"Lihat jadwal":"Atur jadwal aplikasi",false,this::openAway);
        gap(body,14);

        LinearLayout summary=card();
        label(summary,"Fokus hari ini",19,INK,true);
        label(summary,s.p.getInt("sessions."+GardenState.date(),0)+" sesi selesai",16,MUTE,false);
    }
    private int rememberGreeting(String name,int pose){
        long now=System.currentTimeMillis();
        String key=name+"."+pose;
        String turnKey="turn."+key;
        int turn=s.p.getInt(turnKey,-1);
        if(turn<0 || !key.equals(s.p.getString("greeting","")) || (returningHome && now-s.p.getLong("lastHome",0)>=1800000L)){
            turn++;
            s.p.edit().putString("greeting",key).putInt(turnKey,turn).apply();
        }
        s.p.edit().putLong("lastHome",now).apply();
        returningHome=false;
        return Math.max(turn,0);
    }
    private String dialogue(String name,int pose,int turn){
        String[] greeting={"Kita pelan-pelan saja.","Mau mulai dari mana?","Kita mulai satu hal?","Sudah siap? Aku temani.","Ambil waktu untuk fokus.","Siap untuk satu sesi?","Siap? Aku temani."};
        String[][] lines={{greeting[CompanionPalette.index(name)],"Apa yang ingin kamu lakukan dulu?","Ada waktu buat satu hal kecil."},
            {"Tarik napas dulu, ya.","Kita rehat sebentar.","Lemaskan bahumu sejenak."},
            {"Satu sesi selesai. Terima kasih sudah hadir.","Kamu menepati waktumu hari ini.","Selesai. Boleh istirahat sekarang."}};
        int variants=ART[CompanionPalette.index(name)].length/3;
        return lines[pose][(turn + turn/variants)%3];
    }
    private void updateDayTime(){
        long now=System.currentTimeMillis();
        java.time.ZoneId zone=java.time.ZoneId.systemDefault();
        long end=DayClock.nextMidnight(now,zone);
        long start=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli();
        int percent=(int)Math.round(100.0*(end-now)/(end-start));
        dayText.setText(DayClock.remaining(now,zone));dayPct.setText(percent+"%");
        dayBar.setProgress(percent);
    }
    private void dayCard(){
        LinearLayout c=card();
        LinearLayout head=row();c.addView(head,-1,-2);
        TextView kick=label(head,"SISA WAKTU HARI INI",12,MUTE,false);kick.setLetterSpacing(0.12f);kick.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        dayPct=label(head,"",12,INK,false);dayPct.setBackground(surface(WASH,12,false));pad(dayPct,9,3);
        dayText=label(c,"",36,INK,false);
        dayText.setTypeface(Typeface.MONOSPACE);
        dayBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        dayBar.setContentDescription("Sisa waktu hari ini");
        dayBar.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));
        dayBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(WASH));
        c.addView(dayBar,-1,dp(8));updateDayTime();
        label(c,"Hingga tengah malam, sesuai jam HP.",14,MUTE,false);
        Switch show=new Switch(this);
        show.setText("Tampilkan di panel notifikasi");
        show.setTextColor(INK);
        show.setMinimumHeight(dp(48));
        boolean enabled=s.p.getBoolean(DayNotification.ENABLED,false);
        show.setChecked(enabled);
        c.addView(show,-1,-2);
        show.setOnCheckedChangeListener((button,on)->{
            s.put(DayNotification.ENABLED,on);
            if(on)DayNotification.createChannel(this);
            DayNotification.sync(this);
            draw();
            if(on && !DayNotification.allowed(this))notificationPermission();
        });
        if(enabled && !DayNotification.allowed(this))
            action(c,"Izinkan notifikasi",false,this::notificationPermission);
    }
    private void notificationPermission(){
        String perm=android.Manifest.permission.POST_NOTIFICATIONS;
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(perm)!=android.content.pm.PackageManager.PERMISSION_GRANTED
                && (!s.p.getBoolean("asked_day_notifications",false) || shouldShowRequestPermissionRationale(perm))){
            s.put("asked_day_notifications",true);
            requestPermissions(new String[]{perm},NOTIFICATION_REQUEST);
            return;
        }
        boolean appAllowed=getSystemService(NotificationManager.class).areNotificationsEnabled();
        Intent intent=new Intent(appAllowed?Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS:Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        intent.putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());
        if(appAllowed)intent.putExtra(Settings.EXTRA_CHANNEL_ID,DayNotification.CHANNEL);
        startActivity(intent);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==NOTIFICATION_REQUEST){DayNotification.sync(this);draw();}
    }
    private void edit(){readDraft();step=0;draw();}
    private void openAway(){startActivity(new Intent(this,AwayActivity.class));}
    private void rules(){
        label(body,"Aturan",30,INK,true);label(body,"Pilih feed yang ingin kamu batasi.",15,MUTE,false);
        action(body,"Jam Bebas HP",false,this::openAway);gap(body,10);
        for(Feed f:Feed.values()){
            LinearLayout c=card(),r=row();c.addView(r);
            LinearLayout copy=col();r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));label(copy,f.app,20,INK,true);label(copy,f.source+"  →  "+f.target,14,MUTE,false);
            Switch t=new Switch(this);t.setContentDescription("Aktifkan aturan "+f.app);t.setChecked(s.selected(f));t.setMinimumHeight(dp(48));r.addView(t);
            t.setOnCheckedChangeListener((v,on)->{s.put("app."+f.name(),on);if(!s.any())s.disable();});gap(body,8);
        }
        action(body,"Ubah tujuan, batas & waktu",true,this::edit);
        gap(body,9);label(body,"Pengalihan berjalan jika tab asal dan tujuan bisa dikenali di versi aplikasi yang kamu gunakan.",14,MUTE,false);
    }
    private void progress(){
        companion(picture(theme(),2),theme().equals("Kebun")?"Catatan kebun":"Progres bersama "+theme(),"Tujuh hari terakhir di perangkat ini.");
        LinearLayout c=card();String today=GardenState.date();
        label(c,"Hari ini",22,INK,true);label(c,s.p.getInt("redirect."+today,0)+" pengalihan terkonfirmasi",17,INK,false);
        label(c,s.p.getInt("sessions."+today,0)+" sesi mencapai waktu selesai",15,MUTE,false);
        gap(c,10);for(Feed f:Feed.values())if(s.selected(f)||s.usage(f,today)>0){
            long seconds=s.usage(f,today)/1000;
            label(c,f.app+"  ·  "+(seconds>=60?(seconds/60)+" mnt":seconds+" dtk")+(s.reduce()?" / "+s.budget()+" mnt":""),14,INK,false);
        }
        gap(body,12);LinearLayout goalCard=card();
        label(goalCard,GardenState.GOALS[s.goal()],22,INK,true);
        if(s.goal()==0){
            int nights=0;for(int i=0;i<7;i++)if(s.p.getBoolean("night."+LocalDate.now().minusDays(i),false))nights++;
            label(goalCard,nights+" malam dengan jadwal terdeteksi aktif minggu ini.",14,MUTE,false);
            if(!s.timing().equals("schedule"))action(goalCard,"Atur jadwal malam",false,this::edit);
        }else if(s.goal()==1){
            int completed=0;for(int i=0;i<7;i++)completed+=s.p.getInt("sessions."+LocalDate.now().minusDays(i),0);
            label(goalCard,completed+" sesi mencapai akhir timer dalam tujuh hari terakhir.",14,MUTE,false);
        }else{
            String note=s.p.getString("feeling."+today,"");
            label(goalCard,note.isEmpty()?"Bagaimana perasaanmu hari ini?":"Catatan hari ini · "+note,14,MUTE,false);
            action(goalCard,note.isEmpty()?"Catat perasaan":"Ubah catatan",false,()->{
                String[] moods={"Lebih tenang","Biasa saja","Masih terbebani"};
                new AlertDialog.Builder(this).setTitle("Bagaimana rasanya?").setItems(moods,(d,i)->{s.put("feeling."+GardenState.date(),moods[i]);draw();}).setNegativeButton("Lewati",null).show();
            });
        }
        gap(body,12);LinearLayout days=card();label(days,"Sesi fokus minggu ini",22,INK,true);
        LinearLayout bars=row();bars.setGravity(Gravity.BOTTOM);days.addView(bars,-1,-2);
        int peak=1;
        for(int i=0;i<7;i++)peak=Math.max(peak,s.p.getInt("sessions."+LocalDate.now().minusDays(i),0));
        for(int i=6;i>=0;i--){
            LocalDate date=LocalDate.now().minusDays(i);
            int value=s.p.getInt("sessions."+date,0);
            LinearLayout bar=col();bar.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            bar.setContentDescription(date.format(DateTimeFormatter.ofPattern("EEEE, d MMM",new Locale("id","ID")))+": "+value+" sesi fokus");
            bars.addView(bar,new LinearLayout.LayoutParams(0,-2,1));
            label(bar,value>0?Integer.toString(value):"",13,INK,true);
            FrameLayout track=new FrameLayout(this);track.setBackground(surface(WASH,8,false));
            View mark=new View(this);
            mark.setBackground(surface(value>0?GREEN:(MUTE&0x00ffffff)|0x66000000,8,false));
            int barH=value==0?dp(6):dp(16)+dp(80)*value/peak;
            track.addView(mark,new FrameLayout.LayoutParams(-1,barH,Gravity.BOTTOM));
            bar.addView(track,dp(22),dp(96));
            boolean isToday=i==0;
            label(bar,date.format(DateTimeFormatter.ofPattern("EEE",new Locale("id","ID"))),12,isToday?INK:MUTE,isToday);
        }
        boolean hasHistory=false;
        for(int i=0;i<7;i++){
            LocalDate d=LocalDate.now().minusDays(i);String day=d.toString();boolean seen=s.p.contains("redirect."+day)||s.p.contains("sessions."+day);
            for(Feed f:Feed.values())seen|=s.usage(f,day)>0;
            String extra="";
            if(s.p.getBoolean("night."+day,false))extra+=" · Jadwal malam aktif";
            if(s.p.contains("feeling."+day))extra+=" · "+s.p.getString("feeling."+day,"");
            seen|=!extra.isEmpty();
            if(!seen)continue;
            hasHistory=true;gap(days,6);label(days,d.format(DateTimeFormatter.ofPattern("EEE, d MMM",new Locale("id","ID")))+"   ·   "+(seen?s.p.getInt("redirect."+day,0)+" pengalihan, "+s.p.getInt("sessions."+day,0)+" sesi"+extra:"Belum ada catatan"),14,MUTE,false);
        }
        if(!hasHistory)label(days,"Belum ada aktivitas minggu ini.",14,MUTE,false);
        gap(body,10);label(body,"Durasi menghitung waktu saat feed sasaran terdeteksi dan aturan sedang berjalan.",13,MUTE,false);
    }
    private void settingsPage(){
        label(body,"Setelan",28,INK,true);
        label(body,"Atur aturan, izin, dan tampilan Jeda.",15,MUTE,false);
        gap(body,14);
        LinearLayout hero=row();pad(hero,16,14);hero.setBackground(surface(WASH,26,false));body.addView(hero,-1,-2);
        art(hero,picture(theme(),0),84,84,false);
        LinearLayout copy=col();pad(copy,12,0);hero.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        label(copy,"Tema "+theme(),17,INK,true);
        label(copy,serviceEnabled(this)?"Aksesibilitas aktif. Jeda siap bekerja.":"Aksesibilitas belum aktif.",14,MUTE,false);
        gap(body,18);
        label(body,"ATURAN",12,MUTE,false);gap(body,6);
        LinearLayout g=settingGroup();
        settingRow(g,"Ubah tujuan dan jadwal","Tujuan, batas, dan jam aturan",INK,()->{settingsOpen=false;edit();});
        settingRow(g,"Jam Bebas HP","Jeda aplikasi pilihan pada jam tertentu",INK,this::openAway);
        gap(body,16);
        label(body,"AKSES",12,MUTE,false);gap(body,6);
        g=settingGroup();
        settingRow(g,"Izin aksesibilitas",serviceEnabled(this)?"Aktif · ketuk untuk melihat detail":"Belum aktif · ketuk untuk mengaktifkan",INK,this::permission);
        gap(body,16);
        label(body,"TAMPILAN",12,MUTE,false);gap(body,6);
        g=settingGroup();
        settingRow(g,"Tema pendamping",theme()+" · ketuk untuk memilih",INK,this::themes);
        gap(body,16);
        label(body,"INFORMASI",12,MUTE,false);gap(body,6);
        g=settingGroup();
        settingRow(g,"Privasi","Data apa yang disimpan di HP ini",INK,this::privacy);
        gap(body,16);
        label(body,"ZONA BERBAHAYA",12,MUTE,false);gap(body,6);
        g=settingGroup();
        settingRow(g,"Hapus data di perangkat","Semua catatan lokal akan dihapus",INK,this::confirmDelete);
        gap(body,18);
        label(body,"jeda "+BuildConfig.VERSION_NAME,13,MUTE,false);
    }
    private LinearLayout settingGroup(){
        LinearLayout g=col();g.setBackground(surface(WHITE,20,true));body.addView(g,-1,-2);return g;
    }
    private void settingRow(LinearLayout g,String title,String sub,int titleColor,Runnable f){
        if(g.getChildCount()>0){View d=new View(this);d.setBackgroundColor(BORDER);g.addView(d,-1,dp(1));}
        LinearLayout r=row();pad(r,16,14);
        TypedValue tv=new TypedValue();getTheme().resolveAttribute(android.R.attr.selectableItemBackground,tv,true);r.setBackgroundResource(tv.resourceId);
        r.setClickable(true);r.setOnClickListener(v->f.run());
        LinearLayout c=col();r.addView(c,new LinearLayout.LayoutParams(0,-2,1));
        label(c,title,16,titleColor,false);label(c,sub,13,MUTE,false);
        label(r,"›",22,MUTE,false);
        g.addView(r,-1,-2);
    }
    private void privacy(){
        new AlertDialog.Builder(this).setTitle("Privasi").setMessage("Versi Kebun menyimpan tujuan, aturan, waktu penggunaan feed terdeteksi, dan jumlah pengalihan di HP ini. Untuk langganan, token pembelian dikirim ke layanan verifikasi Google Play melalui server Jeda.").setPositiveButton("Tutup",null).show();
    }
    private void confirmDelete(){
        new AlertDialog.Builder(this).setTitle("Hapus aturan dan progres?").setMessage("Semua catatan lokal akan dihapus dan sesi akan berhenti.").setPositiveButton("Hapus",(a,b)->{if(new AwaySchedule(s.p).active(AwaySchedule.now())){notice("Hapus data tersedia setelah Jam Bebas HP selesai.");return;}s.p.edit().clear().apply();DayNotification.sync(this);readDraft();settingsOpen=false;step=0;tab=0;draw();}).setNegativeButton("Batal",null).show();
    }
    private void permission(){
        new AlertDialog.Builder(this).setTitle("Izinkan pengalihan tab?")
        .setMessage("Saat aturan aktif, Jeda memakai Aksesibilitas untuk mengenali elemen layar di aplikasi pilihanmu dan mengetuk tab tujuan. Untuk video pendek yang dikenali, Jeda juga dapat kembali dari pemutar atau menjeda atau melewati kartu video pendek yang sedang diputar di Beranda. Deteksi berlangsung di HP. Isi pesan dan gambar layar tidak disimpan. Kamu bisa mematikan aturan di Beranda atau mencabut izin di setelan Android.\n\nPilih layanan jeda · Kebun, lalu kembali dan aktifkan aturan di Beranda.")
        .setPositiveButton("Setuju, buka setelan",(d,w)->{s.put("consent",true);startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));})
        .setNegativeButton("Nanti",null).show();
    }
    private boolean motionOn(){
        try{return Settings.Global.getFloat(getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f;}catch(RuntimeException e){return true;}
    }
    private void breathe(View v){
        if(!motionOn())return;
        for(String p:new String[]{"scaleX","scaleY"}){
            android.animation.ObjectAnimator a=android.animation.ObjectAnimator.ofFloat(v,p,1f,1.025f);
            a.setDuration(3200);a.setRepeatCount(android.animation.ObjectAnimator.INFINITE);a.setRepeatMode(android.animation.ObjectAnimator.REVERSE);
            a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());a.start();loops.add(a);
        }
    }
    private void drift(View v,long delay){
        if(!motionOn())return;
        android.animation.ObjectAnimator a=android.animation.ObjectAnimator.ofFloat(v,"translationY",0f,-dp(8));
        a.setDuration(3600);a.setStartDelay(delay);a.setRepeatCount(android.animation.ObjectAnimator.INFINITE);a.setRepeatMode(android.animation.ObjectAnimator.REVERSE);
        a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());a.start();loops.add(a);
    }
    private void enterStagger(LinearLayout l){
        if(!motionOn())return;
        for(int i=0;i<l.getChildCount();i++){
            View v=l.getChildAt(i);v.setAlpha(0f);v.setTranslationY(dp(14));
            v.animate().alpha(1f).translationY(0f).setStartDelay(Math.min(i,12)*40L).setDuration(360).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }
    private void chipRows(LinearLayout l,java.util.List<String> names){
        for(int i=0;i<names.size();i+=2){
            LinearLayout r=row();r.setGravity(Gravity.CENTER);
            for(int j=i;j<Math.min(i+2,names.size());j++){
                TextView t=new TextView(this);t.setText(names.get(j));t.setTextSize(13);t.setTextColor(INK);t.setTypeface(Typeface.create("sans-serif-medium",0));
                t.setGravity(Gravity.CENTER);t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setBackground(surface(WHITE,20,false));pad(t,10,7);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));r.addView(t,lp);
            }
            l.addView(r,-1,-2);
        }
    }
    private void notice(String m){Toast.makeText(this,m,Toast.LENGTH_SHORT).show();}
}
