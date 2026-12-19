package app.duet;

import android.content.*;
import android.media.*;
import android.media.session.MediaSession;
import android.os.*;
import android.view.KeyEvent;

final class Macros {
    static final String[] gestures = {"Both buttons","Double tap up","Double tap down","Hold up","Hold down"};
    static final String[] defaults = {"0","0","0","1","2"};
    static final String[] names = {"Play / pause","Next track","Previous track","Play","Pause","Fast forward","Rewind","Volume up","Volume down","Wait","Open assistant"};
    static final int[] codes = {85,87,88,126,127,90,89};
    static String get(SharedPreferences prefs,int i) {
        return prefs.getString("macro"+i,i<defaults.length?defaults[i]:"");
    }
    static int nextTriggerId(SharedPreferences prefs) {
        return Math.max(gestures.length,prefs.getInt("nextTriggerId",gestures.length));
    }
    static boolean triggerActive(SharedPreferences prefs,int i) {
        return prefs.getBoolean("triggerActive"+i,true);
    }
    static String triggerPattern(SharedPreferences prefs,int i) {
        return prefs.getString("triggerPattern"+i,"");
    }
    static String triggerName(SharedPreferences prefs,int i) {
        if(i<gestures.length) return gestures[i];
        String pattern=triggerPattern(prefs,i);
        StringBuilder label=new StringBuilder("Tap sequence");
        for(int j=0;j<pattern.length();j++) label.append(j==0?" · ":" → ").append(pattern.charAt(j)=='0'?"Up":"Down");
        return label.toString();
    }
    static String triggerPattern(int i) {
        if(i==1) return "00";
        if(i==2) return "11";
        return "";
    }
    static String describe(String sequence) {
        if (sequence.isEmpty()) return "Off";
        StringBuilder label = new StringBuilder();
        for (String step : sequence.split(",")) {
            if (label.length()>0) label.append("  →  ");
            label.append(step.startsWith("w") ? step.substring(1)+" ms" : names[Integer.parseInt(step)]);
        }
        return label.toString();
    }
    final Context context;
    final AudioManager audio;
    final Handler queue = new Handler(Looper.getMainLooper());
    Macros(Context context) {
        this.context = context;
        audio = context.getSystemService(AudioManager.class);
    }
    void cancel() { queue.removeCallbacksAndMessages(null); }
    private MediaSession local;
    private final Handler monitor=new Handler(Looper.getMainLooper());
    private int initial;
    private String method;
    private boolean sampling;
    static String lastHardware="No volume request yet";
    private final Runnable readback=this::report;
    private void report() {
        sampling=false;
        String result=method+"   "+initial+" → "+audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                +" / "+audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (context instanceof Buttons) lastHardware=result;
        else android.widget.Toast.makeText(context,result,android.widget.Toast.LENGTH_SHORT).show();
    }
    void close() {
        cancel();
        monitor.removeCallbacksAndMessages(null);
        sampling=false;
        if(local!=null) {
            local.release();
            local=null;
        }
    }
    void volume(int key) {
        if (!sampling) initial=audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        sampling=true;
        monitor.removeCallbacks(readback);
        method="Media session";
        try {
            // Leave this session inactive. The player's media buttons and audio focus stay intact.
            if(local==null) {
                local=new MediaSession(context,"DuetVolume");
                local.setPlaybackToLocal(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            }
            local.getController().adjustVolume(key==0 ? AudioManager.ADJUST_RAISE :
                    AudioManager.ADJUST_LOWER,AudioManager.FLAG_SHOW_UI);
        } catch(RuntimeException denied) {
            method="Request failed ("+denied.getClass().getSimpleName()+")";
            android.util.Log.w("Duet",method,denied);
        }
        monitor.postDelayed(readback,400);
    }
    void openAssistant() {
        Intent intent = new Intent(Intent.ACTION_VOICE_COMMAND)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException error) {
            android.widget.Toast.makeText(context,
                    "No voice assistant is available. Check your default assistant settings.",
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }
    void vibrate(VibrationPreset preset) {
        Vibrator vibrator = context.getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        VibrationEffect pulse = preset.effect(vibrator.hasAmplitudeControl());
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(pulse,new VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK).build());
            } else {
                vibrator.vibrate(pulse,new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).build());
            }
        } catch (SecurityException denied) {
            android.util.Log.w("Duet","Vibration blocked by system",denied);
        }
    }
    void run(String sequence, SharedPreferences preferences) {
        run(sequence,preferences,0);
    }
    void run(String sequence, SharedPreferences preferences,long initialDelay) {
        cancel();
        if (sequence.isEmpty()) return;
        if (preferences.getBoolean("buzz", true)) vibrate(VibrationPreset.selected(preferences));
        long delay = initialDelay;
        for (String step : sequence.split(",")) {
            if (step.startsWith("w")) delay += Integer.parseInt(step.substring(1));
            else {
                int action = Integer.parseInt(step);
                queue.postDelayed(() -> {
                    if (action == 10) openAssistant();
                    else if (action>=7) volume(action-7);
                    else {
                        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,codes[action]));
                        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,codes[action]));
                    }
                },delay);
                delay += 80;
            }
        }
    }
}
