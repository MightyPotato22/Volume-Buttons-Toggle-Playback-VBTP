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
        default int triggerLimit() { return 5; }
        default String triggerPattern(int gesture) {
            return gesture==1 ? "00" : gesture==2 ? "11" : "";
        }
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
    static final class Tap {
        final int key, volume;
        final long time;
        final boolean nativePassed;
        Tap(int key,int volume,long time,boolean nativePassed) {
            this.key=key; this.volume=volume; this.time=time; this.nativePassed=nativePassed;
        }
    }
    final java.util.ArrayList<Tap> taps = new java.util.ArrayList<>();
    long tapDeadline;
    int exactGesture=-1, exactLength;
    boolean passDown(int key,boolean repeat) {
        if (!passed[key]) return false;
        if (!repeat) return true;
        return !shortcut[key] && volumeDirection(out.holdSteps(key),key)==key;
    }
    void single(int key) {
        if (!out.systemKeys()) out.volume(key);
    }
    String tapPattern() {
        StringBuilder sequence=new StringBuilder();
        for(Tap tap:taps) sequence.append(tap.key);
        return sequence.toString();
    }
    int exactMatch(String sequence) {
        for(int i=1;i<out.triggerLimit();i++) {
            String pattern=out.triggerPattern(i);
            if(out.enabled(i) && sequence.equals(pattern)) return i;
        }
        return -1;
    }
    boolean hasPrefix(String sequence) {
        for(int i=1;i<out.triggerLimit();i++) {
            String pattern=out.triggerPattern(i);
            if(out.enabled(i) && pattern.startsWith(sequence)) return true;
        }
        return false;
    }
    boolean hasLongerPrefix(String sequence) {
        for(int i=1;i<out.triggerLimit();i++) {
            String pattern=out.triggerPattern(i);
            if(out.enabled(i) && pattern.length()>sequence.length() && pattern.startsWith(sequence)) return true;
        }
        return false;
    }
    boolean startsSequence(int key) { return hasPrefix(""+key); }
    boolean sequenceRelevant(int key) { return !taps.isEmpty() || startsSequence(key); }
    void deliverTap(Tap tap) {
        if(out.systemKeys() && tap.nativePassed) return;
        out.volume(tap.key);
    }
    void triggerSequence(int gesture,int length) {
        if(out.systemKeys() && length>0 && taps.get(0).volume>=0)
            out.restoreVolume(taps.get(0).volume);
        out.trigger(gesture);
        for(int i=0;i<length;i++) taps.remove(0);
        exactGesture=-1;
        exactLength=0;
        analyzeTaps(taps.isEmpty()?0:taps.get(taps.size()-1).time);
    }
    void analyzeTaps(long time) {
        while(!taps.isEmpty()) {
            String sequence=tapPattern();
            int match=exactMatch(sequence);
            if(match>=0) {
                if(hasLongerPrefix(sequence)) {
                    exactGesture=match;
                    exactLength=taps.size();
                    tapDeadline=time+window;
                    return;
                }
                triggerSequence(match,taps.size());
                return;
            }
            if(hasPrefix(sequence)) {
                tapDeadline=time+window;
                return;
            }
            if(exactGesture>=0) {
                int gesture=exactGesture, length=exactLength;
                triggerSequence(gesture,length);
                return;
            }
            deliverTap(taps.remove(0));
            exactGesture=-1;
            exactLength=0;
        }
        tapDeadline=0;
    }
    void flushTaps() {
        if(exactGesture>=0 && exactLength<=taps.size()) {
            int gesture=exactGesture, length=exactLength;
            triggerSequence(gesture,length);
        }
        while(!taps.isEmpty()) deliverTap(taps.remove(0));
        exactGesture=-1;
        exactLength=0;
        tapDeadline=0;
    }
    void recordTap(int key,long time) {
        if(taps.isEmpty() && !startsSequence(key)) { single(key); return; }
        if(!taps.isEmpty() && time-taps.get(taps.size()-1).time>window) flushTaps();
        taps.add(new Tap(key,initialVolume[key],time,passed[key]));
        analyzeTaps(time);
    }
    final Output out;
    final int window, hold;
    final boolean[] down = new boolean[2], used = new boolean[2], repeating = new boolean[2];
    final long[] start = new long[2], due = new long[2];
    Gestures(Output output, int window, int hold) {
        this.out = output;
        this.window = window;
        this.hold = hold;
    }
    void press(int key, long time) {
        tick(time);
        if (down[key]) return;
        int other = 1-key;
        initialVolume[key] = out.systemKeys() && startsSequence(key) ? out.volumeLevel() : -1;
        shortcut[key] = false;
        boolean sequenceContinuation=!taps.isEmpty() && hasPrefix(tapPattern()+key);
        passed[key] = out.systemKeys() && !sequenceContinuation;
        down[key] = true;
        start[key] = time;
        if (down[other] && !used[other] && time-start[other] < window && out.enabled(0)) {
            flushTaps();
            used[key] = used[other] = true;
            shortcut[key] = shortcut[other] = true;
            out.trigger(0);
        } else {
            due[key] = time + (out.enabled(3+key) ? hold : window);
        }
    }
    void release(int key, long time, boolean cancelled) {
        if (!down[key]) return;
        if (!cancelled) {
            tick(time);
            if (!used[key]) {
                recordTap(key,time);
            }
        }
        if (cancelled) initialVolume[key] = -1;
        down[key] = used[key] = repeating[key] = false;
    }
    long tick(long time) {
        long next = Long.MAX_VALUE;
        if(tapDeadline!=0 && time>=tapDeadline) flushTaps();
        if(tapDeadline!=0) next=Math.min(next,tapDeadline);
        for (int k=0;k<2;k++) {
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
                flushTaps();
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
