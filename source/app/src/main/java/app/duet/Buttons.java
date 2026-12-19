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
    private int pendingVolumeTarget=-1;
    private long nextMacroDelay;
    private final Runnable deferredVolumeRestore=()->{
        int target=pendingVolumeTarget;
        if(target>=0 && macros!=null && volumeLevel()!=target) {
            try { macros.audio.setStreamVolume(AudioManager.STREAM_MUSIC,target,0); }
            catch (SecurityException denied) {
                android.util.Log.w("Duet","Could not finish volume compensation",denied);
            }
        }
    };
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
        boundaryAtPress[0] = boundaryAtPress[1] = -1;
        macros.cancel();
        engine = new Gestures(this,prefs.getInt("window",250),prefs.getInt("hold",600));
    }
    public void onSharedPreferenceChanged(SharedPreferences p,String key) {
        if (!ShortcutSession.requested(this) && ShortcutSession.running) ShortcutSession.stop(this);
        if (!"session".equals(key)) reset();
    }
    public boolean enabled(int i) {
        return i>=0 && Macros.triggerActive(prefs,i) && !Macros.get(prefs,i).isEmpty();
    }
    public void trigger(int i) {
        long delay=nextMacroDelay;
        nextMacroDelay=0;
        macros.run(Macros.get(prefs,i),prefs,delay);
    }
    public boolean systemKeys() { return prefs.getBoolean("immediateKeys",false); }
    public String holdSteps(int key) { return Macros.get(prefs,3+key); }
    public void volume(int key) { macros.volume(key); }
    public int triggerLimit() { return Macros.nextTriggerId(prefs); }
    public String triggerPattern(int gesture) {
        return gesture<Macros.gestures.length ? Macros.triggerPattern(gesture) : Macros.triggerPattern(prefs,gesture);
    }
    public int volumeLevel() { return macros.audio.getStreamVolume(AudioManager.STREAM_MUSIC); }
    public void restoreVolume(int level) {
        if(level<0) return;
        pendingVolumeTarget=level;
        nextMacroDelay=190;
        timer.removeCallbacks(deferredVolumeRestore);
        try {
            if (volumeLevel() != level)
                macros.audio.setStreamVolume(AudioManager.STREAM_MUSIC,level,0);
        } catch (SecurityException denied) {
            android.util.Log.w("Duet","Could not restore volume after double tap",denied);
        }
        // Android may finish applying passed hardware key events after the
        // accessibility callback. Reassert the pre-gesture level twice.
        timer.postDelayed(deferredVolumeRestore,85);
        timer.postDelayed(deferredVolumeRestore,170);
    }
    protected boolean onKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (code!=KeyEvent.KEYCODE_VOLUME_UP && code!=KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        if (engine==null || !prefs.getBoolean("active",true)) return false;
        if (macros.audio.getMode()!=AudioManager.MODE_NORMAL) {
            reset();
            return false;
        }
        int key = code==KeyEvent.KEYCODE_VOLUME_UP ? 0 : 1;
        if (!enabled(0) && !enabled(1+key) && Gestures.volumeDirection(holdSteps(key),key)==key
                && !engine.sequenceRelevant(key)) return false;
        keepCpuAwakeForGesture();
        boolean pass;
        if (e.getAction()==KeyEvent.ACTION_DOWN) {
            if (e.getRepeatCount()==0) {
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
                // At a limit the first key did not change media volume. Prevent
                // the other key from moving it away when the chord is recognized.
                if (systemKeys() && engine.shortcut[key] && engine.down[1-key]
                        && engine.shortcut[1-key] && boundaryAtPress[1-key] >= 0) {
                    engine.passed[key] = false;
                }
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
