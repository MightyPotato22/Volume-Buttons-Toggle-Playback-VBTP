package app.duet;

import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

public final class Buttons extends AccessibilityService implements Gestures.Output, SharedPreferences.OnSharedPreferenceChangeListener {
    static boolean connected;
    SharedPreferences prefs;
    Gestures engine;
    Macros macros;
    final Handler timer = new Handler(Looper.getMainLooper());
    PowerManager.WakeLock gestureWakeLock;
    final Runnable releaseWakeLock=()->{
        if (gestureWakeLock!=null && gestureWakeLock.isHeld()) gestureWakeLock.release();
    };
    void keepCpuAwakeForGesture() {
        if (!prefs.getBoolean("screenOffGestures",false)) return;
        try {
            if (gestureWakeLock==null) {
                PowerManager pm=getSystemService(PowerManager.class);
                gestureWakeLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Duet:VolumeGesture");
                gestureWakeLock.setReferenceCounted(false);
            }
            timer.removeCallbacks(releaseWakeLock);
            gestureWakeLock.acquire(10000);
            timer.postDelayed(releaseWakeLock,6000);
        } catch (RuntimeException error) {
            android.util.Log.w("Duet","Could not hold CPU awake for screen-off gesture",error);
        }
    }
    final Runnable alarm = this::schedule;
    void schedule() {
        timer.removeCallbacks(alarm);
        long when = engine.tick(SystemClock.uptimeMillis());
        if (when != Long.MAX_VALUE) timer.postAtTime(alarm,when);
    }
    protected void onServiceConnected() {
        super.onServiceConnected();
        record("Connecting");
        macros = new Macros(this);
        prefs = getSharedPreferences("duet",0);
        prefs.registerOnSharedPreferenceChangeListener(this);
        reset();
        connected = true;
        ShortcutSession.connectionChanged(true);
        record("Connected");
    }
    void record(String event) {
        getSharedPreferences("service",0).edit().putString("last",event)
            .putLong("when",System.currentTimeMillis()).apply();
    }
    void reset() {
        timer.removeCallbacks(alarm);
        macros.cancel();
        engine = new Gestures(this,prefs.getInt("window",250),prefs.getInt("hold",600));
    }
    public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        if (!ShortcutSession.requested(this) && ShortcutSession.running) ShortcutSession.stop(this);
        if (!"session".equals(key)) reset();
    }
    public boolean enabled(int i) { return !Macros.get(prefs,i).isEmpty(); }
    public void trigger(int i) { macros.run(Macros.get(prefs,i),prefs); }
    public boolean systemKeys() { return prefs.getBoolean("immediateKeys",false); }
    public String holdSteps(int key) { return Macros.get(prefs,3+key); }
    public void volume(int key) { macros.volume(key); }
    protected boolean onKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (code!=KeyEvent.KEYCODE_VOLUME_UP && code!=KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        if (engine==null || !prefs.getBoolean("active",true)) return false;
        if (macros.audio.getMode()!=AudioManager.MODE_NORMAL) {
            reset();
            return false;
        }
        int key = code==KeyEvent.KEYCODE_VOLUME_UP ? 0 : 1;
        if (!enabled(0) && !enabled(1+key) && Gestures.volumeDirection(holdSteps(key),key)==key) return false;
        keepCpuAwakeForGesture();
        boolean pass;
        if (e.getAction()==KeyEvent.ACTION_DOWN) {
            if (e.getRepeatCount()==0) {
                if (engine.down[key]) engine.release(key,e.getEventTime(),true);
                engine.press(key,e.getEventTime());
            }
            pass = engine.passDown(key,e.getRepeatCount()!=0);
        } else if (e.getAction()==KeyEvent.ACTION_UP) {
            if (!engine.down[key]) return false;
            pass = engine.passed[key];
            engine.release(key,e.getEventTime(),e.isCanceled());
        } else return false;
        schedule();
        return !pass;
    }
    public void onAccessibilityEvent(AccessibilityEvent e) {}
    public void onInterrupt() { if (engine!=null) reset(); }
    public boolean onUnbind(Intent intent) {
        connected = false;
        ShortcutSession.connectionChanged(false);
        record("Disconnected");
        if (prefs!=null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        timer.removeCallbacks(alarm);
        timer.removeCallbacks(releaseWakeLock);
        if (gestureWakeLock!=null && gestureWakeLock.isHeld()) gestureWakeLock.release();
        if (macros!=null) macros.close();
        engine=null;
        return super.onUnbind(intent);
    }
}
