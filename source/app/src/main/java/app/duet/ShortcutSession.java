package app.duet;

import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.Toast;

// Shares the accessibility service's process. Only Android binds Buttons.
public final class ShortcutSession extends Service {
    private static final String CHANNEL = "shortcuts";
    private static final int ID = 14;
    static boolean running;
    static ShortcutSession current;
    final Runnable timeout=()->{
        if (!Buttons.connected || !requested(this)) stopSelf();
    };
    static void connectionChanged(boolean connected) {
        ShortcutSession service=current;
        if (service==null) return;
        service.timer.removeCallbacks(service.timeout);
        if (!connected) service.timer.postDelayed(service.timeout,30000);
    }
    final Handler timer = new Handler(Looper.getMainLooper());
    public IBinder onBind(Intent intent) { return null; }

    static boolean requested(Context c) {
        SharedPreferences p=c.getSharedPreferences("duet",0);
        return p.getBoolean("session",false) && p.getBoolean("active",true);
    }
    static void stop(Context c) {
        c.stopService(new Intent(c,ShortcutSession.class));
    }
    static void sync(Activity screen) { sync(screen,false); }
    static void sync(Activity screen,boolean setup) {
        if (!requested(screen)) {
            if (running) stop(screen);
            return;
        }
        if (setup && running && !Buttons.connected && current!=null) {
            current.timer.removeCallbacks(current.timeout);
            current.timer.postDelayed(current.timeout,180000);
        }
        if (!running && (setup || Buttons.connected)) {
            try {
                screen.startForegroundService(new Intent(screen,ShortcutSession.class).putExtra("setup",setup));
            } catch (IllegalStateException | SecurityException ex) {
                failed(screen,ex);
            }
        }
    }
    static void failed(Context c,RuntimeException ex) {
        android.util.Log.w("Duet","Cannot start foreground session",ex);
        c.getSharedPreferences("duet",0).edit().putBoolean("session",false).apply();
        Toast.makeText(c,"Android blocked background mode. Check Duet’s battery settings.",Toast.LENGTH_LONG).show();
        c.getSharedPreferences("service",0).edit().putLong("failure",System.currentTimeMillis()).apply();
    }
    public int onStartCommand(Intent intent,int flags,int startId) {
        if (!requested(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Volume shortcuts",NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            PendingIntent open=PendingIntent.getActivity(this,0,
                new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder builder=new Notification.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.status).setContentTitle("Duet volume shortcuts")
                .setContentText("Tap to manage gestures or turn off background mode.")
                .setShowWhen(false).setOngoing(true).setContentIntent(open);
            if (Build.VERSION.SDK_INT>=31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
            startForeground(ID,builder.build());
            running=true;
            current=this;
        } catch (RuntimeException ex) {
            failed(this,ex);
            stopSelf();
            return START_NOT_STICKY;
        }
        timer.removeCallbacks(timeout);
        if (!Buttons.connected) {
            boolean setup=intent!=null && intent.getBooleanExtra("setup",false);
            timer.postDelayed(timeout,setup ? 180000 : 30000);
        }
        return START_STICKY;
    }
    public void onDestroy() {
        timer.removeCallbacksAndMessages(null);
        current=null;
        running=false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
