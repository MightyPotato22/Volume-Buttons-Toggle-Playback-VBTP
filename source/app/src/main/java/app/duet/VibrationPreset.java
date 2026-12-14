package app.duet;

import android.content.SharedPreferences;
import android.os.VibrationEffect;

enum VibrationPreset {
    CLICK("click", "Click",
        new long[]{0, 25},
        new int[]{0, 175},
        new long[]{0, 25}),
    THUMP("thump", "Thump",
        new long[]{0, 90},
        new int[]{0, 255},
        new long[]{0, 90}),
    DOUBLE_TAP("double_tap", "Double tap",
        new long[]{0, 34, 50, 42},
        new int[]{0, 205, 0, 245},
        new long[]{0, 34, 50, 42}),
    HEARTBEAT("heartbeat", "Heartbeat",
        new long[]{0, 45, 28, 28},
        new int[]{0, 255, 0, 160},
        new long[]{0, 45, 28, 28}),
    WHOOP("whoop", "Whoop",
        new long[]{0, 24, 22, 24, 14, 25, 32, 24, 22},
        new int[]{0, 95, 0, 150, 0, 200, 255, 165, 90},
        new long[]{0, 24, 22, 24, 14, 55});

    static final String PREFERENCE = "vibrationPreset";

    final String id;
    final String label;
    private final long[] timings;
    private final int[] amplitudes;
    private final long[] fallback;

    VibrationPreset(String id, String label, long[] timings, int[] amplitudes, long[] fallback) {
        this.id = id;
        this.label = label;
        this.timings = timings;
        this.amplitudes = amplitudes;
        this.fallback = fallback;
    }

    static VibrationPreset selected(SharedPreferences preferences) {
        String id = preferences.getString(PREFERENCE, THUMP.id);
        for (VibrationPreset preset : values()) {
            if (preset.id.equals(id)) return preset;
        }
        return THUMP;
    }

    VibrationEffect effect(boolean amplitudeControl) {
        if (amplitudeControl) {
            return VibrationEffect.createWaveform(timings, amplitudes, -1);
        }
        return VibrationEffect.createWaveform(fallback, -1);
    }
}
