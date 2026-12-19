package app.duet;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;

public class MainActivity extends Activity {
    static final int INK=0xfff5f2fb, SUB=0xffc4bdcf, PURPLE=0xffc2aaff,
        LIGHT=0xff36313f, SURFACE=0xff211e28, WHITE=0xfff5f2fb,
        MINT=0xffa0f4d1, DARK=0xff15121b;
    SharedPreferences p;
    Macros player;
    LinearLayout page;
    ScrollView scroll;
    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    GradientDrawable bg(int color,int radius) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    LinearLayout box(boolean row) {
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(row?0:1);
        if(row) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    void pad(View v,int x,int y) { v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    void add(LinearLayout l,View v,int gap) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(l.getOrientation()==1?-1:-2,-2);
        lp.topMargin=dp(gap);
        l.addView(v,lp);
    }
    void fill(LinearLayout l,View v) { l.addView(v,new LinearLayout.LayoutParams(0,-2,1)); }
    TextView label(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2),1);
        return t;
    }
    TextView button(String s,int color,int back,Runnable action) {
        TextView t=label(s,15,color,true);
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x256542da),bg(back,16),null));
        t.setGravity(Gravity.CENTER);
        pad(t,12,10);
        t.setMinHeight(dp(48));
        t.setOnClickListener(v->action.run());
        return t;
    }
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        p=getSharedPreferences("duet",0);
        player=new Macros(this);
        scroll=new ScrollView(this);
        page=box(false);
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),
                in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });
        setContentView(scroll);
    }
    final SharedPreferences.OnSharedPreferenceChangeListener listener=(prefs,key)-> {
        if ("last".equals(key) || "failure".equals(key)) render();
    };
    // A settings link may put this activity inside another app's task.
    // Only change tasks rooted in Duet, including an existing pre-upgrade task.
    void updateRecents() {
        boolean exclude=p.getBoolean("excludeRecents",true);
        try {
            for(ActivityManager.AppTask task:getSystemService(ActivityManager.class).getAppTasks()) {
                ActivityManager.RecentTaskInfo info=task.getTaskInfo();
                if (info==null || info.baseIntent==null ||
                    !getComponentName().equals(info.baseIntent.getComponent())) continue;
                boolean hidden=(info.baseIntent.getFlags() & Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)!=0;
                if(hidden!=exclude) task.setExcludeFromRecents(exclude);
            }
        } catch(SecurityException | IllegalArgumentException e) {
            android.util.Log.w("Duet","Recents preference unavailable",e);
        }
    }
    String onReturn;
    protected void onResume() {
        super.onResume();
        updateRecents();
        onReturn=savedState()+" / "+(Buttons.connected?"connected":"disconnected")+
            " / "+(ShortcutSession.running?"running":"stopped");
        getSharedPreferences("service",0).registerOnSharedPreferenceChangeListener(listener);
        render();
    }
    protected void onPause() {
        getSharedPreferences("service",0).unregisterOnSharedPreferenceChangeListener(listener);
        super.onPause();
    }
    String savedState() {
        try {
            String list=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            ComponentName self=new ComponentName(this,Buttons.class);
            if(list!=null) for(String entry:list.split(":"))
                if(self.equals(ComponentName.unflattenFromString(entry))) return "On";
            return "Off";
        } catch(SecurityException denied) { return "Unavailable"; }
    }
    void details() {
        SharedPreferences log=getSharedPreferences("service",0);
        long when=log.getLong("when",0);
        String event=when==0?"No connection recorded":log.getString("last","")+" at "+
            java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(when));
        String version = "?";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
        String message="VBPT "+version+"  •  Android "+Build.VERSION.RELEASE+
            "\nSaved service setting     "+savedState()+
            "\nLive connection     "+(Buttons.connected?"Connected":"Disconnected")+
            "\nForeground service     "+(ShortcutSession.running?"Running":"Stopped")+
            "\nOn app return (setting / link / service)\n"+onReturn+
            "\nBattery Saver     "+(getSystemService(PowerManager.class).isPowerSaveMode()?"On":"Off")+
            "\nBattery optimization     "+(getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())?"Exempt":"Standard")+
            "\nLast button volume request\n"+Macros.lastHardware+
            "\nLast event     "+event;
        if(Build.VERSION.SDK_INT>=28) message+="\nBackground restricted     "+
            (getSystemService(ActivityManager.class).isBackgroundRestricted()?"Yes":"No");
        if(Build.VERSION.SDK_INT>=30) {
            try {
                for(ApplicationExitInfo info:getSystemService(ActivityManager.class)
                        .getHistoricalProcessExitReasons(getPackageName(),0,1)) {
                    message+="\nLast process exit     Code "+info.getReason()+" at "+
                        java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(info.getTimestamp()));
                }
            } catch(SecurityException ignored) {}
        }
        new AlertDialog.Builder(this).setTitle("Connection details").setMessage(message)
            .setPositiveButton("Close",null).show();
    }
    protected void onStop() { player.cancel(); super.onStop(); }
    protected void onDestroy() { player.close(); super.onDestroy(); }
    void testVolume(int key) { player.volume(key); }
    void section(String title) { add(page,label(title,21,INK,true),26); }
    void render() {
        ShortcutSession.sync(this);
        int y=scroll.getScrollY();
        page.removeAllViews();
        int offset=Math.max(dp(20),(getResources().getDisplayMetrics().widthPixels-dp(520))/2);
        page.setPadding(offset,dp(22),offset,dp(40));
        LinearLayout header=box(true);
        fill(header,label("VBPT",34,INK,true));
        boolean active=p.getBoolean("active",true);
        boolean ready=Buttons.connected;
        boolean waiting=!ready && savedState().equals("On");
        TextView status=label(ready?(active?"●  Active":"Paused"):waiting?"Waiting":"Setup needed",13,ready&&active?0xff8fe0be:PURPLE,true);
        status.setBackground(bg(ready&&active?0xff253b34:LIGHT,24));
        pad(status,13,8);
        add(header,status,0);
        add(page,header,0);

        LinearLayout hero=box(false);
        hero.setBackground(bg(DARK,26));
        pad(hero,20,20);
        LinearLayout art=box(true);
        TextView keys=label("＋   &   −",20,MINT,true);
        add(art,keys,0);
        View wave=new View(this) {
            final Paint paint=new Paint(1);
            protected void onDraw(Canvas c) {
                paint.setStrokeWidth(dp(3));
                paint.setStrokeCap(Paint.Cap.ROUND);
                for(int i=0;i<getWidth()/dp(7);i++) {
                    float h=dp(2)+(float)Math.abs(Math.sin(i*.42)*Math.cos(i*.79))*dp(17);
                    paint.setColor(i%7<3?0xffb899ff:0xff8664dc);
                    float x=getWidth()-dp(3+i*7);
                    c.drawLine(x,getHeight()/2f-h,x,getHeight()/2f+h,paint);
                }
            }
        };
        wave.setMinimumHeight(dp(44));
        fill(art,wave);
        add(hero,art,0);
        add(hero,label(ready?"Shortcuts ready":waiting?"Connecting":"Set up shortcuts",22,WHITE,true),10);
        String combo=Macros.get(p,0);
        add(hero,label(ready?(combo.isEmpty()?"This gesture is off.":Macros.describe(combo)):
            waiting?"The service switch is saved. Android has not connected Duet yet. If this persists, restart the phone and check again.":
            "Turn on the main switch for VBPT volume shortcuts in Accessibility. The shortcut switch alone does not enable the service.",15,0xffddd3f3,false),6);
        if(!ready) add(hero,button("Open accessibility settings",DARK,MINT,()->{
            new AlertDialog.Builder(this).setTitle("Allow volume shortcuts?")
                .setMessage("Android gives Duet access to key events. Duet processes only volume keys, never reads your screen and sends no data off your phone.\n\nIn Accessibility, select VBPT volume shortcuts under installed or downloaded apps and turn it on.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->{
                    ShortcutSession.sync(this,true);
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }).show();
        }),18);
        else add(hero,toggle("Enable gestures","active",WHITE),10);
        add(page,hero,18);
        {
            LinearLayout session=box(false);
            session.setBackground(bg(SURFACE,22));
            pad(session,16,12);
            add(session,toggle("Hide from recents","excludeRecents",INK),0);
            if (active) {
            add(session,toggle("Keep shortcuts running","session",INK),0);
            }
            add(session,button("Connection details",PURPLE,LIGHT,this::details),8);
            add(page,session,14);
        }
        section("Triggers & macros");

        LinearLayout card=box(false);
        card.setBackground(bg(SURFACE,22));
        int shown=0;
        for(int i=0;i<Macros.nextTriggerId(p);i++) {
            if(!Macros.triggerActive(p,i)) continue;
            final int index=i;
            if(shown++>0) {
                View line=new View(this);
                line.setBackgroundColor(0xff393542);
                card.addView(line,-1,dp(1));
            }
            LinearLayout row=box(true);
            pad(row,14,11);
            TextView icon=label(i==0?"±":i==1?"↑↑":i==2?"↓↓":i==3?"↑":i==4?"↓":"··",18,PURPLE,true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(bg(LIGHT,14));
            row.addView(icon,dp(44),dp(44));
            LinearLayout words=box(false);
            pad(words,13,0);
            add(words,label(Macros.triggerName(p,i),15,INK,true),0);
            String seq=Macros.get(p,i);
            String summary=(i==3||i==4) && seq.isEmpty() ? "Repeat media volume" :
                    seq.isEmpty() ? "No actions · Tap to configure" : Macros.describe(seq);
            if ((i==3||i==4) && !seq.isEmpty() && Gestures.volumeDirection(seq,i-3)>=0) summary+=" · Repeat";
            add(words,label(summary,13,SUB,false),4);
            fill(row,words);
            TextView remove=button("×",PURPLE,WHITE,()->removeTrigger(index));
            remove.setContentDescription("Remove "+Macros.triggerName(p,index));
            remove.setMinWidth(dp(44));
            remove.setTextSize(21);
            add(row,remove,0);
            row.setOnClickListener(v->edit(index));
            row.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x35c2aaff),null,bg(SURFACE,20)));
            add(card,row,0);
        }
        if(shown==0) add(card,label("No triggers. Add a tap sequence to start.",14,SUB,false),16);
        add(page,card,14);
        add(page,button("+  Add trigger sequence",PURPLE,LIGHT,this::addTrigger),10);
        section("Settings");
        LinearLayout timing=box(false);
        timing.setBackground(bg(SURFACE,22));
        pad(timing,16,14);
        add(timing,toggle("Pass first press to Android","immediateKeys",INK),0);
        slider(timing,"Tap window","window",100,450,250);
        slider(timing,"Hold duration","hold",500,2000,600);
        add(timing,toggle("Handle gestures with screen off","screenOffGestures",INK),0);
        add(timing,button("Power button settings",PURPLE,LIGHT,()->{
            new AlertDialog.Builder(this).setTitle("Power button shortcuts")
                .setMessage("Power-button gestures are controlled by Android and your phone. Look for power button or shortcut settings to assign your assistant.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Open settings",(d,w)->{
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    catch (ActivityNotFoundException error) {
                        Toast.makeText(this,"Could not open settings",Toast.LENGTH_SHORT).show();
                    }
                }).show();
        }),8);
        add(timing,toggle("Vibrate on gesture","buzz",INK),6);
        add(timing,button("Vibration preset · " + VibrationPreset.selected(p).label,
                PURPLE,LIGHT,this::chooseVibration),4);
        LinearLayout tests=box(true);
        fill(tests,button("Volume −",PURPLE,LIGHT,()->testVolume(1)));
        tests.addView(new View(this),dp(8),1);
        fill(tests,button("Volume +",PURPLE,LIGHT,()->testVolume(0)));
        add(timing,tests,8);
        add(page,timing,14);
        
        add(page,button("Restore defaults",PURPLE,LIGHT,()->new AlertDialog.Builder(this)
            .setTitle("Reset gestures and timing?").setMessage("This will replace your custom macros.")
            .setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->{
                p.edit().clear().putBoolean("excludeRecents",p.getBoolean("excludeRecents",true)).putBoolean("active",p.getBoolean("active",true)).apply();render();
            }).show()),18);
        scroll.post(()->scroll.scrollTo(0,y));
    }
    void chooseVibration() {
        VibrationPreset[] presets = VibrationPreset.values();
        String[] labels = new String[presets.length];
        for (int i = 0; i < presets.length; i++) labels[i] = presets[i].label;
        int[] selected = {VibrationPreset.selected(p).ordinal()};
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Vibration preset")
                .setSingleChoiceItems(labels, selected[0], (d, choice) -> {
                    selected[0] = choice;
                    player.vibrate(presets[choice]);
                })
                .setNeutralButton("Preview", null)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    p.edit().putString(VibrationPreset.PREFERENCE, presets[selected[0]].id).apply();
                    render();
                })
                .show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                player.vibrate(presets[selected[0]]));
    }

    void removeTrigger(int index) {
        p.edit().putBoolean("triggerActive"+index,false).putString("macro"+index,"").apply();
        render();
    }

    void addTrigger() {
        ArrayList<String> pattern=new ArrayList<>();
        ScrollView container=new ScrollView(this);
        LinearLayout body=box(false);
        pad(body,20,12);
        container.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Build trigger sequence")
                .setView(container).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        class TriggerEditor {
            void append(String key) { if(pattern.size()<8) { pattern.add(key); draw(); } }
            void draw() {
                body.removeAllViews();
                add(body,label("Add the volume-button taps in order. Match requires the same sequence.",14,SUB,false),0);
                for(int i=0;i<pattern.size();i++) {
                    final int n=i;
                    LinearLayout row=box(true);
                    fill(row,button((i+1)+"   Tap volume "+(pattern.get(i).equals("0")?"up":"down"),INK,LIGHT,()->{}));
                    TextView remove=button("×",PURPLE,WHITE,()->{pattern.remove(n);draw();});
                    remove.setContentDescription("Remove trigger step "+(i+1));
                    remove.setMinWidth(dp(48));
                    add(row,remove,0);
                    add(body,row,6);
                }
                LinearLayout addButtons=box(true);
                fill(addButtons,button("+ Up tap",PURPLE,LIGHT,()->append("0")));
                View gap=new View(MainActivity.this);
                addButtons.addView(gap,dp(8),dp(1));
                fill(addButtons,button("+ Down tap",PURPLE,LIGHT,()->append("1")));
                add(body,addButtons,12);
                StringBuilder description=new StringBuilder("Trigger: ");
                for(int i=0;i<pattern.size();i++) description.append(i==0?"":" → ").append(pattern.get(i).equals("0")?"Up":"Down");
                add(body,label(pattern.size()<2?"Add at least two taps. Up to eight taps per trigger.":description.toString(),13,SUB,false),10);
            }
        }
        TriggerEditor editor=new TriggerEditor();
        editor.draw();
        dialog.setOnDismissListener(d->player.cancel());
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(pattern.size()<2) {
                Toast.makeText(this,"Add at least two taps to make a trigger",Toast.LENGTH_SHORT).show();
                return;
            }
            int id=Macros.nextTriggerId(p);
            StringBuilder value=new StringBuilder();
            for(String key:pattern) value.append(key);
            p.edit().putInt("nextTriggerId",id+1).putString("triggerPattern"+id,value.toString())
                    .putBoolean("triggerActive"+id,true).putString("macro"+id,"").apply();
            dialog.dismiss();
            render();
            edit(id);
        });
    }

    Switch toggle(String text,String key,int color) {
        Switch s=new Switch(this);
        s.setText(text);
        s.setTextSize(16);
        s.setTextColor(color);
        s.setMinHeight(dp(48));
        s.setChecked(p.getBoolean(key,!"session".equals(key) && !"immediateKeys".equals(key) && !"screenOffGestures".equals(key)));
        s.setOnCheckedChangeListener((v,on)->{
            p.edit().putBoolean(key,on).apply();
            if(key.equals("excludeRecents")) updateRecents();
            if(key.equals("session")) {
                ShortcutSession.sync(this,on);
                if(on && Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},14);
            }
            if(key.equals("active")) render();
        });
        return s;
    }
    void slider(LinearLayout parent,String name,String key,int min,int max,int def) {
        LinearLayout row=box(true);
        fill(row,label(name,16,INK,true));
        TextView value=label(p.getInt(key,def)+" ms",14,PURPLE,true);
        add(row,value,0);
        add(parent,row,8);
        SeekBar bar=new SeekBar(this);
        bar.setContentDescription(name);
        bar.setMinimumHeight(dp(48));
        bar.setMax((max-min)/25);
        bar.setProgress((p.getInt(key,def)-min)/25);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int progress,boolean user) {
                value.setText((min+progress*25)+" ms");
                p.edit().putInt(key,min+progress*25).apply();
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        add(parent,bar,0);
    }
    void edit(int index) {
        ArrayList<String> steps=new ArrayList<>();
        String old=Macros.get(p,index);
        if(!old.isEmpty()) for(String step:old.split(",")) steps.add(step);
        ScrollView container=new ScrollView(this);
        LinearLayout body=box(false);
        pad(body,20,12);
        container.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(Macros.triggerName(p,index))
            .setView(container).setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(d,w)->{
                p.edit().putString("macro"+index,String.join(",",steps)).apply();
                render();
            }).create();
        dialog.setOnDismissListener(d->player.cancel());
        class Editor {
            void set(int i,String step) {
                if(i==steps.size()) steps.add(step);
                else steps.set(i,step);
                draw();
            }
            void choose(int i) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Choose action")
                    .setItems(Macros.names,(d,w)->{
                        if(w != 9) set(i,""+w);
                        else {
                            String[] times={"100","250","500","750","1000","1500","2000","3000","5000","10000","30000"};
                            String[] labels=new String[times.length];
                            for(int j=0;j<times.length;j++) labels[j]=times[j]+" ms";
                            new AlertDialog.Builder(MainActivity.this).setTitle("Wait time")
                                .setItems(labels,(a,n)->set(i,"w"+times[n])).show();
                        }
                    }).show();
            }
            void draw() {
                player.cancel();
                body.removeAllViews();
                add(body,label(steps.isEmpty()?((index==3||index==4)?"Hold to adjust media volume. Add a step to override it.":"Off · Add a step to enable this trigger."):"Tap a step to change it. Remove all steps to disable this trigger.",14,SUB,false),0);
                for(int j=0;j<steps.size();j++) {
                    final int i=j;
                    LinearLayout row=box(true);
                    String step=steps.get(i);
                    fill(row,button((i+1)+"   "+(step.startsWith("w")?"Wait ":"")+Macros.describe(step),INK,LIGHT,()->choose(i)));
                    TextView remove=button("×",PURPLE,WHITE,()->{steps.remove(i); draw();});
                    remove.setContentDescription("Remove step "+(i+1));
                    remove.setMinWidth(dp(48));
                    remove.setTextSize(22);
                    add(row,remove,0);
                    add(body,row,8);
                }
                if(steps.size()<12) add(body,button("+  Add step",PURPLE,LIGHT,()->choose(steps.size())),10);
                if(!steps.isEmpty()) {
                    add(body,button("Test macro",DARK,PURPLE,()->player.run(String.join(",",steps),p)),14);
                    add(body,button("Stop test",SUB,WHITE,player::cancel),4);
                }
            }
        }
        new Editor().draw();
        dialog.show();
    }
}
