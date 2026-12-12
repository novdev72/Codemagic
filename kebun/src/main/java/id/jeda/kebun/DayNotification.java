package id.jeda.kebun;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.time.ZoneId;

public final class DayNotification extends BroadcastReceiver {
    static final String ENABLED = "show_day_countdown";
    static final String CHANNEL = "day_countdown";
    private static final int ID = 2400;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Runnable rollover;

    @Override public void onReceive(Context context, Intent intent) {
        sync(context);
    }

    static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Sisa waktu hari ini",
                NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Hitung mundur sampai tengah malam");
        channel.setShowBadge(false);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    static boolean allowed(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static void sync(Context context) {
        Context app = context.getApplicationContext();
        NotificationManager nm = app.getSystemService(NotificationManager.class);
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        Intent receiver = new Intent(app, DayNotification.class);
        PendingIntent alarm = PendingIntent.getBroadcast(app, ID, receiver, PendingIntent.FLAG_IMMUTABLE);
        if (rollover != null) {
            handler.removeCallbacks(rollover);
            rollover = null;
        }
        if (!new GardenState(app).p.getBoolean(ENABLED, false) || !allowed(app)) {
            alarms.cancel(alarm);
            nm.cancel(ID);
            return;
        }
        createChannel(app);
        long now = System.currentTimeMillis();
        long midnight = DayClock.nextMidnight(now, ZoneId.systemDefault());
        long remaining = midnight - now;
        Intent home = new Intent(app, GardenActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open = PendingIntent.getActivity(app, ID, home, PendingIntent.FLAG_IMMUTABLE);
        Notification note = new Notification.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_day_clock)
                .setContentTitle("Sisa waktu hari ini").setContentText("Sampai pukul 00.00")
                .setContentIntent(open).setWhen(midnight).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
                .setOnlyAlertOnce(true).setOngoing(true).setTimeoutAfter(remaining)
                .build();
        nm.notify(ID, note);
        // Refresh immediately while this process is awake; the OS alarm also survives process death.
        rollover = () -> sync(app);
        handler.postDelayed(rollover, remaining);
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnight, alarm);
    }
}
