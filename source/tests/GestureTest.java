package app.duet;

public class GestureTest implements Gestures.Output {
    String events = "";
    boolean[] on = {true,true,true,true,true};
    Gestures g = new Gestures(this,250,600);
    boolean nativeKeys;
    String assignment="1";
    public boolean systemKeys() { return nativeKeys; }
    public String holdSteps(int key) { return on[3+key]?assignment:""; }
    public boolean enabled(int i) { return on[i]; }
    public void trigger(int i) { events+="M"+i; }
    public void volume(int key) { events+="V"+key; }
    void check(String expected) {
        if (!events.equals(expected)) throw new AssertionError(events+" expected "+expected);
        events="";
    }
    void tap(int k,long t) { g.press(k,t); g.release(k,t+40,false); }
    void run(int k) {
        int other = 1-k;
        tap(k,0); g.tick(289); check(""); g.tick(290); check("V"+k);
        tap(k,500); tap(k,789); g.tick(1200); check("M"+(k+1));
        tap(k,1300); tap(k,1590); g.tick(2000); check("V"+k+"V"+k);
        g.press(k,2100); g.press(other,2349); g.tick(3100);
        g.release(k,3200,false); g.release(other,3300,false); g.tick(4000); check("M0");
        g.press(k,4500); g.tick(5099); check(""); g.tick(5100); check("M"+(k+3));
        g.release(k,6000,false); check("");
        g.press(k,7000); g.release(k,7010,true); g.tick(8000); check("");
        on[1+k]=false; tap(k,8500); check("V"+k);
        on[3+k]=false; g.press(k,9000); g.tick(9250); check("V"+k);
        if (g.tick(9400)!=9425) throw new AssertionError("missing repeat timer");
        check(""); g.tick(9425); check("V"+k);
        g.tick(9545); check("V"+k);
        g.release(k,9600,false); g.tick(9900); check("");
        on[0]=false; g.press(k,10000); tap(other,10020); g.release(k,10100,false);
        g.tick(11000); check("V"+k+"V"+other);
    }
    void volumeOnly(int k) {
        on[1]=on[2]=on[3]=on[4]=false;
        tap(k,10); check("V"+k);
        g.press(k,1000); g.press(1-k,1200); g.tick(2000); check("M0");
        g.release(k,2010,false); g.release(1-k,2020,false); check("");
        g.press(k,3000); g.tick(3250); check("V"+k);
        g.tick(3425); check("V"+k);
        g.release(k,3430,true); g.tick(3800); check("");
        g.press(k,4000); g.tick(4250); check("V"+k);
        if (g.tick(8000)!=Long.MAX_VALUE) throw new AssertionError("repeat timeout");
        check("");
    }
    void assigned(int key,int target) {
        assignment=""+(7+target);
        tap(key,100); g.tick(390); check("V"+key);
        g.press(key,500); g.tick(1099); check("");
        g.tick(1100); g.tick(1220); g.tick(1340); check("V"+target+"V"+target+"V"+target);
        g.release(key,1350,false); g.tick(2500); check("");
        tap(key,3000); tap(key,3100); g.tick(4000); check("M"+(1+key));
        assignment="7,w500,8";
        g.press(key,5000); g.tick(5600); g.tick(6000); check("M"+(3+key));
        g.release(key,6050,false); check("");
    }
    void isolated(int k) {
        assignment=""+(7+k);
        for(int window=100;window<=450;window+=25) {
            g=new Gestures(this,window,600);
            g.press(k,100);
            if(g.passDown(k,false) || g.passed[k]) throw new AssertionError("first tap leaked");
            g.release(k,140,false);
            g.tick(140+window-1);
            check("");
            g.press(k,140+window-1);
            if(g.passDown(k,false) || g.passed[k]) throw new AssertionError("second tap leaked");
            g.release(k,200+window,false);
            g.tick(3000);
            check("M"+(1+k));
            tap(k,4000);
            g.tick(4040+window);
            check("V"+k);
            g.press(k,5000);
            g.press(1-k,5050);
            if(g.passed[k] || g.passed[1-k]) throw new AssertionError("chord leaked");
            g.tick(6000); check("M0");
        }
    }
    void nativeMode(int k) {
        nativeKeys=true;
        assignment=""+(7+k);
        g.press(k,100);
        if (!g.passDown(k,false)) throw new AssertionError("tap intercepted");
        g.release(k,140,false); g.tick(500); check("");
        g.press(k,700); g.tick(1400);
        if (!g.passDown(k,true)) throw new AssertionError("repeat intercepted");
        g.release(k,1500,false); g.tick(2000); check("");
        tap(k,3000); g.press(k,3100);
        if (g.passDown(k,false)) throw new AssertionError("extra volume");
        g.release(k,3170,false); g.tick(4000); check("M"+(1+k));
        assignment="1";
        g.press(k,5000); g.tick(5600);
        if (g.passDown(k,true)) throw new AssertionError("repeat on track");
        g.release(k,6100,false); check("M"+(3+k));
    }
    public static void main(String[] args) {
        for(int k=0;k<2;k++) {
            new GestureTest().isolated(k);
            new GestureTest().nativeMode(k);
            new GestureTest().assigned(k,k);
            new GestureTest().assigned(k,1-k);
        }
        new GestureTest().volumeOnly(0);
        new GestureTest().volumeOnly(1);
        new GestureTest().run(0);
        new GestureTest().run(1);
        System.out.println("Both key orders passed");
    }
}
