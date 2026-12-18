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
    private final int[] boundaryAtPress = {-1, -1};
    private final Handler correctionTimer = new Handler(Looper.getMainLooper());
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
        correctionTimer.removeCallbacksAndMessages(null);
        boundaryAtPress[0] = boundaryAtPress[1] = -1;
        macros.cancel();
        engine = new Gestures(this,prefs.getInt("window",250),prefs.getInt("hold",600));
    }
    public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        if (!ShortcutSession.requested(this) && ShortcutSession.running) ShortcutSession.stop(this);
        if (!"session".equals(key)) reset();
    }
    public boolean enabled(int i) { return !Macros.get(prefs,i).isEmpty(); }
    public void trigger(int i) {
        if (i == 0 && systemKeys()) {
            int first = engine.down[0] && engine.start[0] < engine.start[1] ? 0 : 1;
            int boundary = boundaryAtPress[first];
            if (boundary >= 0) {
                correctionTimer.postDelayed(() -> restoreBoundary(first, boundary), 200);
            }
        }
        macros.run(Macros.get(prefs,i),prefs);
    }

    private void restoreBoundary(int first, int boundary) {
        AudioManager audio = macros.audio;
        int current = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int expected = boundary + (first == 0 ? -1 : 1);
        if (current != expected) return;
        try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, boundary, AudioManager.FLAG_SHOW_UI);
        } catch (SecurityException error) {
            android.util.Log.w("VBPT", "Could not restore media volume", error);
        }
    }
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
                correctionTimer.removeCallbacksAndMessages(null);
                boundaryAtPress[key] = -1;
                if (systemKeys() && enabled(0) && !engine.down[1-key]) {
                    AudioManager audio = macros.audio;
                    int level = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                    int limit = key == 0 ? audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            : (Build.VERSION.SDK_INT >= 28 ? audio.getStreamMinVolume(AudioManager.STREAM_MUSIC) : 0);
                    if (level == limit) boundaryAtPress[key] = limit;
                }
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
        correctionTimer.removeCallbacksAndMessages(null);
        if (gestureWakeLock!=null && gestureWakeLock.isHeld()) gestureWakeLock.release();
        if (macros!=null) macros.close();
        engine=null;
        return super.onUnbind(intent);
    }
}
