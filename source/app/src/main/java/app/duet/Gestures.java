package app.duet;

// Key 0 is up, key 1 is down. All timestamps use uptime milliseconds.
final class Gestures {
    interface Output {
        boolean enabled(int gesture);
        void trigger(int gesture);
        String holdSteps(int key);
        boolean systemKeys();
        void volume(int key);
        default int volumeLevel() { return -1; }
        default void restoreVolume(int level) {}
    }
    static int volumeDirection(String steps,int key) {
        if (steps.isEmpty()) return key;
        if ("7".equals(steps)) return 0;
        if ("8".equals(steps)) return 1;
        return -1;
    }
    final boolean[] passed = new boolean[2], shortcut = new boolean[2];
    final int[] direction = new int[2];
    final int[] initialVolume = {-1,-1};
    boolean passDown(int key,boolean repeat) {
        if (!passed[key]) return false;
        if (!repeat) return true;
        return !shortcut[key] && volumeDirection(out.holdSteps(key),key)==key;
    }
    void single(int key) {
        if (!out.systemKeys()) out.volume(key);
    }
    final Output out;
    final int window, hold;
    final boolean[] down = new boolean[2], used = new boolean[2], repeating = new boolean[2];
    final long[] start = new long[2], pending = new long[2], due = new long[2];
    Gestures(Output output, int window, int hold) {
        this.out = output;
        this.window = window;
        this.hold = hold;
    }
    void press(int key, long time) {
        tick(time);
        if (down[key]) return;
        int other = 1-key;
        if (pending[key] == 0) {
            initialVolume[key] = out.systemKeys() && out.enabled(1+key) ? out.volumeLevel() : -1;
        }
        shortcut[key] = false;
        passed[key] = out.systemKeys();
        down[key] = true;
        start[key] = time;
        if (down[other] && !used[other] && time-start[other] < window && out.enabled(0)) {
            flush(other);
            flush(key);
            used[key] = used[other] = true;
            shortcut[key] = shortcut[other] = true;
            out.trigger(0);
        } else if (pending[key] != 0) {
            pending[key] = 0;
            used[key] = true;
            passed[key] = false;
            shortcut[key] = true;
            if (out.systemKeys() && initialVolume[key] >= 0) out.restoreVolume(initialVolume[key]);
            initialVolume[key] = -1;
            out.trigger(1+key);
        } else {
            due[key] = time + (out.enabled(3+key) ? hold : window);
        }
    }
    void release(int key, long time, boolean cancelled) {
        if (!down[key]) return;
        if (!cancelled) {
            tick(time);
            if (!used[key]) {
                if (out.enabled(1+key)) pending[key] = time + window;
                else {
                    single(key);
                    initialVolume[key] = -1;
                }
            }
        }
        if (cancelled && pending[key] == 0) initialVolume[key] = -1;
        down[key] = used[key] = repeating[key] = false;
    }
    void flush(int key) {
        if (pending[key] != 0) {
            pending[key] = 0;
            single(key);
            initialVolume[key] = -1;
        }
    }
    long tick(long time) {
        long next = Long.MAX_VALUE;
        for (int k=0;k<2;k++) {
            if (pending[k] != 0 && time >= pending[k]) flush(k);
            if (pending[k] != 0) next = Math.min(next,pending[k]);
            if (!down[k]) continue;
            // Bound repeats if Android drops the release. Never catch up in bursts.
            if (repeating[k]) {
                if (time-start[k] >= 4000) {
                    repeating[k] = false;
                    continue;
                }
                if (time >= due[k]) {
                    out.volume(direction[k]);
                    due[k] = time + 120;
                }
                next = Math.min(next,due[k]);
                continue;
            }
            if (used[k]) continue;
            if (time >= due[k]) {
                used[k] = true;
                direction[k] = volumeDirection(out.holdSteps(k),k);
                if (direction[k]<0) {
                    shortcut[k] = true;
                    out.trigger(3+k);
                    continue;
                }
                if (passed[k] && direction[k]==k) continue;
                out.volume(direction[k]);
                repeating[k] = true;
                due[k] = Math.max(start[k]+425, time+120);
                next = Math.min(next,due[k]);
                continue;
            }
            next = Math.min(next,due[k]);
        }
        return next;
    }
}
