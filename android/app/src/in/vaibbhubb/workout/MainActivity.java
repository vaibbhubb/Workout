package in.vaibbhubb.workout;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    private static final int BG=0xff090b0a, PANEL=0xff131713, LINE=0xff303b30, WHITE=0xfff5f8f4,
        MUTED=0xffb2bdb4, ACID=0xffcbf77b, DARK=0xff172011;
    private static final int NAV=0xff101410, TINT=0xff222f1d;
    private int lastRenderedTab=-1;
    private LocalDate sessionDate=LocalDate.now();
    private boolean showingSession=false;
    private JSONObject sessionDrafts=new JSONObject();
    private SessionPlan currentSession;
    private TextView sessionCount,sessionPraise,sessionFinish;
    private ProgressBar sessionBar;
    private static final int CAMERA=145, PHOTO=146;
    private static final int MATCH=ViewGroup.LayoutParams.MATCH_PARENT, WRAP=ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final String[] DAYS={"monday","tuesday","wednesday","thursday","friday","saturday","sunday"};
    private static final String[] SHORT_DAYS={"Mon","Tue","Wed","Thu","Fri","Sat","Sun"};
    private static final String[] TABS={"Workout","Food","History"};
    private static final DateTimeFormatter DISPLAY=DateTimeFormatter.ofPattern("EEE, d MMM yyyy");
    private SharedPreferences prefs;
    private LinearLayout content, root;
    private ScrollView pageScroll;
    private int restoreScroll=-1;
    private String exerciseGroup;
    private EditText mealDish,mealPortion,mealCalories,mealProtein,mealAnswer;
    private String dish="",portion="",calories="",protein="",answer="",question="",estimateNote="",mealId="";
    private LocalDate mealDate=LocalDate.now(),historyDate=LocalDate.now();
    private JSONObject routine=new JSONObject();
    private JSONArray entries=new JSONArray();
    private Bitmap bitmap;
    private byte[] photoJpeg;
    private final PhotoConsent photoConsent=new PhotoConsent();
    private int photoGeneration;
    private boolean requesting=false, syncing=false;
    private String syncStatus="";
    private JSONObject tutorialLinks=new JSONObject();
    private boolean showProgress=false;
    private int progressDays=56;
    private int tab=0,day=LocalDate.now().getDayOfWeek().getValue()-1;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("workout-local",MODE_PRIVATE);
        try{sessionDrafts=new JSONObject(prefs.getString("session_plans","{}"));}catch(Exception ignored){}
        try(InputStream in=getAssets().open("routine.json")){routine=new JSONObject(new String(readBounded(in,65536),StandardCharsets.UTF_8));}
        catch(Exception ignored){}
        try(InputStream in=getAssets().open("videos.json")){
            tutorialLinks=new JSONObject(new String(readBounded(in,16000),StandardCharsets.UTF_8));
        }catch(Exception ignored){}
        try{entries=new JSONArray(prefs.getString("entries","[]"));}
        catch(Exception ignored){}
        if(state!=null){
            photoConsent.start(state.getString("cameraConsent",""),prefs.getString(PhotoConsent.KEY,""));
            tab=state.getInt("tab");day=state.getInt("day",day);
            showProgress=state.getBoolean("showProgress");progressDays=state.getInt("progressDays",56);
            showingSession=state.getBoolean("showingSession");
            sessionDate=dateOf(state.getString("sessionDate",""),LocalDate.now());
            dish=state.getString("dish","");portion=state.getString("portion","");calories=state.getString("calories","");
            protein=state.getString("protein","");mealId=state.getString("mealId","");
            mealDate=dateOf(state.getString("mealDate",""),LocalDate.now());
            historyDate=dateOf(state.getString("historyDate",""),LocalDate.now());
        }else{
            new File(getCacheDir(),CaptureProvider.FILE).delete();
        }
        if(state==null)onInitialScreen();
        show();
    }
    // Production boots into Workout. The separately built fixture activity overrides only this hook.
    protected void onInitialScreen(){}
    protected final void openPreviewHistory(boolean trends){tab=2;showProgress=trends;}
    protected final void openPreviewSession(){
        tab=0;showingSession=true;sessionDate=LocalDate.now();
        try{sessionDrafts=new JSONObject(prefs.getString("session_plans","{}"));}catch(Exception ignored){}
    }
    @Override protected void onSaveInstanceState(Bundle out){
        pullMeal();
        out.putString("cameraConsent",photoConsent.pending());
        out.putInt("tab",tab);out.putInt("day",day);
        out.putBoolean("showProgress",showProgress);out.putInt("progressDays",progressDays);
        out.putBoolean("showingSession",showingSession);out.putString("sessionDate",sessionDate.toString());
        out.putString("dish",dish);out.putString("portion",portion);out.putString("calories",calories);
        out.putString("protein",protein);out.putString("mealDate",mealDate.toString());out.putString("mealId",mealId);
        out.putString("historyDate",historyDate.toString());
        super.onSaveInstanceState(out);
    }
    private void show(){
        mealDish=mealPortion=mealCalories=mealProtein=mealAnswer=null;
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        LinearLayout header=row();header.setPadding(dp(21),dp(12),dp(16),dp(12));
        ImageView mark=new ImageView(this);
        mark.setImageResource(R.drawable.portrait);
        mark.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mark.setBackground(background(PANEL,16,LINE));mark.setClipToOutline(true);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(dp(42),dp(42));mp.rightMargin=dp(11);
        header.addView(mark,mp);
        LinearLayout identity=column();
        TextView brand=label(getApplicationInfo().loadLabel(getPackageManager()).toString(),20,WHITE,true);brand.setIncludeFontPadding(false);
        identity.addView(brand);
        TextView privacy=label(prefs.getString("sync_site","").isEmpty()?"PERSONAL LOG":"MANUAL SYNC",10,ACID,true);
        privacy.setLetterSpacing(.12f);identity.addView(privacy);
        header.addView(identity,new LinearLayout.LayoutParams(0,WRAP,1));
        header.addView(button("Settings",false,this::settings),new LinearLayout.LayoutParams(WRAP,dp(48)));
        root.addView(header);
        ScrollView sc=new ScrollView(this);pageScroll=sc;sc.setFillViewport(true);sc.setVerticalScrollBarEnabled(false);
        content=column();content.setPadding(dp(20),dp(8),dp(20),dp(23));content.setFocusableInTouchMode(true);
        sc.addView(content,new ScrollView.LayoutParams(MATCH,WRAP));
        root.addView(sc,new LinearLayout.LayoutParams(MATCH,0,1));
        if(tab==0){if(showingSession)sessionPlanner();else workout();}
        else if(tab==1)food();
        else history();
        View border=new View(this);border.setBackgroundColor(LINE);root.addView(border,new LinearLayout.LayoutParams(MATCH,dp(1)));
        LinearLayout nav=row();nav.setBackgroundColor(NAV);nav.setPadding(dp(9),dp(6),dp(9),dp(7));
        for(int i=0;i<TABS.length;i++){
            final int ix=i;
            TextView t=navButton(i,tab==i,()->{if(tab!=ix){pullMeal();tab=ix;show();}});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,WRAP,1);p.setMargins(dp(4),0,dp(4),0);nav.addView(t,p);
        }
        root.addView(nav);
        boolean animate=lastRenderedTab>=0&&lastRenderedTab!=tab&&android.animation.ValueAnimator.areAnimatorsEnabled();
        lastRenderedTab=tab;
        setContentView(root);
        content.requestFocus();
        if(restoreScroll>=0){int y=restoreScroll;restoreScroll=-1;sc.post(()->sc.scrollTo(0,y));}
        if(animate){
            content.setAlpha(.72f);content.setTranslationY(dp(8));
            content.animate().alpha(1).translationY(0).setDuration(165)
              .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }
    private TextView navButton(int index,boolean active,Runnable click){
        Button b=new Button(this);
        b.setText(TABS[index]);b.setAllCaps(false);b.setTextSize(12);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setTextColor(active?ACID:MUTED);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(62));b.setMinimumHeight(dp(62));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(dp(3),dp(7),dp(3),dp(6));
        b.setCompoundDrawablePadding(dp(4));
        Glyph icon=new Glyph(index,active?ACID:MUTED);
        icon.setBounds(0,0,dp(21),dp(21));b.setCompoundDrawables(null,icon,null,null);
        b.setBackground(ripple(active?TINT:NAV,15,active?LINE:NAV));
        b.setSelected(active);b.setOnClickListener(v->click.run());
        return b;
    }
    private static final class Glyph extends android.graphics.drawable.Drawable {
        final int index;
        final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        Glyph(int index,int color){this.index=index;paint.setColor(color);paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(1.65f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);}
        @Override public void draw(android.graphics.Canvas c){
            android.graphics.Rect r=getBounds();c.save();c.translate(r.left,r.top);c.scale(r.width()/24f,r.height()/24f);
            if(index==0){
                c.drawRoundRect(4,7,8,17,1.3f,1.3f,paint);c.drawRoundRect(16,7,20,17,1.3f,1.3f,paint);
                c.drawLine(2,10,2,14,paint);c.drawLine(22,10,22,14,paint);c.drawLine(8,12,16,12,paint);
            }else if(index==1){
                c.drawCircle(12,12,7.4f,paint);c.drawCircle(12,12,4.4f,paint);
                c.drawLine(2,5,2,19,paint);c.drawLine(22,5,22,19,paint);
            }else{
                c.drawRoundRect(4,5,20,20,2.5f,2.5f,paint);
                c.drawLine(8,3,8,7,paint);c.drawLine(16,3,16,7,paint);c.drawLine(4,10,20,10,paint);
                c.drawLine(8,14,12,14,paint);c.drawLine(8,17,15,17,paint);
            }
            c.restore();
        }
        @Override public void setAlpha(int a){paint.setAlpha(a);invalidateSelf();}
        @Override public void setColorFilter(android.graphics.ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }
    private void workout(){
        heading("01  /  TRAIN","Training plan","Six training days, form guides and a place to log your sets.");
        LinearLayout trainingActions=row();
        equal(trainingActions,button("Plan gym session",true,()->{showingSession=true;show();}));
        equal(trainingActions,button("＋ Log cardio",false,()->cardioDialog(LocalDate.now(),null)));
        add(content,trainingActions,12);
        HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips=row();
        for(int i=0;i<SHORT_DAYS.length;i++){
            final int d=i;
            TextView chip=button(SHORT_DAYS[i],d==day,()->{day=d;exerciseGroup=null;show();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(61),dp(46));lp.setMargins(0,0,dp(7),0);
            chips.addView(chip,lp);
        }
        hs.addView(chips);add(content,hs,15);
        JSONObject d=routine.optJSONObject(DAYS[day]);
        if(d==null){
            LinearLayout box=card(content);
            add(box,label(day==6?"Sunday — rest":"Routine unavailable",20,WHITE,true),5);
            add(box,label(day==6?"Rest, recover, or take an easy walk.":"The bundled workout could not be loaded.",15,MUTED,false),0);
            return;
        }
        LinearLayout dayCard=card(content);
        GradientDrawable hero=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff233322,0xff111a14});
        hero.setCornerRadius(dp(19));hero.setStroke(dp(1),0xff41523d);dayCard.setBackground(hero);
        add(dayCard,kicker(String.format(Locale.ROOT,"DAY %02d  /  SESSION",day+1)),7);
        add(dayCard,label(d.optString("dayTitle"),23,WHITE,true),5);
        add(dayCard,label(d.optString("focus"),15,MUTED,false),4);
        JSONObject tl=d.optJSONObject("timeline");
        if(tl!=null){
            add(dayCard,label(tl.optString("warmup")+"  ·  "+tl.optString("lifting")+"  ·  "+tl.optString("finisher"),13,ACID,false),0);
        }
        currentSession=loadSession(sessionDate);
        showExerciseChoices();
        add(content,kicker("SUGGESTED ROUTINE"),6);
        JSONArray es=d.optJSONArray("exercises");
        if(es!=null)for(int i=0;i<es.length();i++){
            JSONObject ex=es.optJSONObject(i);if(ex==null)continue;
            LinearLayout c=card(content);
            add(c,kicker(String.format(Locale.ROOT,"EXERCISE  %02d",i+1)),6);
            add(c,label(ex.optString("name"),20,WHITE,true),6);
            add(c,label(ex.optString("setsReps")+"  ·  Starting guide: "+ex.optString("startWeight"),14,ACID,false),3);
            add(c,label(ex.optString("cue"),14,MUTED,false),8);
            LinearLayout actions=row();
            equal(actions,button("Form guide",false,()->guide(ex)));
            equal(actions,button("Log exercise",true,()->exerciseDialog(ex,null)));
            add(c,actions,6);
            String tutorial=tutorialLinks.optString(ex.optString("name"));
            String videoLabel=tutorial.matches("[A-Za-z0-9_-]{11}")?"Watch form tutorial":"Search YouTube for form";
            add(c,button(videoLabel,false,()->openVideo(ex.optString("name"),tutorial)),0);
        }
        JSONObject f=d.optJSONObject("finisher");
        if(f!=null){
            LinearLayout c=card(content);add(c,label(f.optString("title"),17,WHITE,true),8);
            JSONArray items=f.optJSONArray("items");
            if(items!=null)for(int i=0;i<items.length();i++){
                JSONObject fin=items.optJSONObject(i);if(fin==null)continue;
                add(c,label(fin.optString("name"),15,ACID,true),2);
                add(c,label(fin.optString("protocol"),14,MUTED,false),10);
            }
        }
    }
    private SessionPlan loadSession(LocalDate date){
        try{return SessionPlan.restore(sessionDrafts.optJSONObject(date.toString()),date);}
        catch(Exception e){notice("Could not read the saved draft for this date.");return SessionPlan.blank(date);}
    }
    private boolean storeSession(){
        try{
            JSONObject change=new JSONObject(sessionDrafts.toString());
            if(currentSession.slots.isEmpty())change.remove(currentSession.date.toString());
            else change.put(currentSession.date.toString(),currentSession.encode());
            if(!prefs.edit().putString("session_plans",change.toString()).commit())throw new IOException("Local draft save failed");
            sessionDrafts=change;
            return true;
        }catch(Exception e){notice("Couldn't save this draft on your phone.");return false;}
    }
    private void redrawSession(){
        restoreScroll=pageScroll==null?0:pageScroll.getScrollY();
        show();
    }
    private void sessionPlanner(){
        currentSession=loadSession(sessionDate);
        heading("01  /  TRAIN","Gym session","Choose exercises, then tick every set you actually finish.");
        LinearLayout links=row();
        equal(links,button("‹ Routine",false,()->{showingSession=false;show();}));
        equal(links,button(sessionDate.format(DISPLAY),false,()->pickDate(sessionDate,d->{sessionDate=d;day=d.getDayOfWeek().getValue()-1;exerciseGroup=null;show();})));
        add(content,links,11);
        LinearLayout progress=card(content);
        add(progress,kicker("SESSION PROGRESS"),5);
        sessionCount=label("",23,WHITE,true);
        sessionCount.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(progress,sessionCount,7);
        sessionBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        sessionBar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACID));
        sessionBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(LINE));
        LinearLayout.LayoutParams g=new LinearLayout.LayoutParams(MATCH,dp(13));g.bottomMargin=dp(8);
        progress.addView(sessionBar,g);
        sessionPraise=label("",19,ACID,true);
        add(progress,sessionPraise,4);
        add(progress,label("Draft on phone • Only saved sets appear in History.",13,MUTED,false),8);
        sessionFinish=button("Save checked sets",true,this::finishSession);
        add(progress,sessionFinish,0);
        LinearLayout planned=card(content);
        add(planned,kicker("BUILD YOUR SESSION"),4);
        JSONObject selected=routine.optJSONObject(DAYS[day]);
        String title=selected==null?"Full exercise library":selected.optString("dayTitle");
        add(planned,label(title,18,WHITE,true),5);
        add(planned,label("Start with 3–4 suggestions, or pick from relevant muscle groups (up to "+SessionPlan.MAX_EXERCISES+").",13,MUTED,false),8);
        LinearLayout presets=row();
        equal(presets,button("Suggest 3",false,()->fillSession(3)));
        equal(presets,button("Suggest 4",false,()->fillSession(4)));
        add(planned,presets,8);
        for(SessionPlan.Slot slot:currentSession.slots){
            LinearLayout box=card(content);
            int order=currentSession.slots.indexOf(slot)+1;
            add(box,kicker(String.format(Locale.ROOT,"EXERCISE  %02d",order)),4);
            add(box,label(slot.title,20,WHITE,true),6);
            LinearLayout presets2=row();
            equal(presets2,button("2 sets",slot.planned==2,()->changePlanned(slot,2)));
            equal(presets2,button("3 sets",slot.planned==3,()->changePlanned(slot,3)));
            add(box,presets2,7);
            add(box,label("Enter each set, then tick it when complete.",13,MUTED,false),4);
            for(int i=0;i<slot.planned;i++){
                int set=i;
                CheckBox tick=new CheckBox(this);
                tick.setMinHeight(dp(48));tick.setText("Set "+(i+1));
                tick.setContentDescription(slot.title+", set "+(i+1)+", completed");
                tick.setChecked(slot.done(i));
                tick.setOnCheckedChangeListener((v,done)->{
                    boolean before=currentSession.complete();
                    slot.toggle(set,done);
                    if(!storeSession()){
                        slot.toggle(set,!done);
                        tick.setOnCheckedChangeListener(null);
                        tick.setChecked(!done);
                        redrawSession();
                        return;
                    }
                    renderSessionProgress(!before&&currentSession.complete());
                });
                LinearLayout line=row(),left=column(),right=column();
                equal(line,tick);equal(line,left);equal(line,right);
                EditText reps=field(left,"Reps",slot.count(i),true,false);
                EditText weight=field(right,"Kg (opt.)",slot.load(i),true,true);
                watchDraft(reps,()->slot.counts[set]=value(reps));
                watchDraft(weight,()->slot.loads[set]=value(weight));
                add(box,line,6);
            }
            String video=tutorialLinks.optString(slot.title);
            String tutorial=video.matches("[A-Za-z0-9_-]{11}")?"Watch form tutorial":"Search YouTube for form";
            add(box,button(tutorial,false,()->openVideo(slot.title,video)),7);
            add(box,button("Remove exercise",false,()->removeSessionExercise(slot)),0);
        }
        if(!currentSession.slots.isEmpty())add(content,button("Save checked sets",true,this::finishSession),6);
        if(!currentSession.slots.isEmpty())add(content,button("Clear this draft",false,()->
            new AlertDialog.Builder(this).setTitle("Clear workout draft?")
                .setMessage("No workout will be saved.")
                .setNegativeButton("Keep draft",null).setPositiveButton("Clear",(d,w)->{
                    currentSession=SessionPlan.blank(sessionDate);if(storeSession())show();
                }).show()),3);
        showExerciseChoices();
        renderSessionProgress(false);
    }
    private void renderSessionProgress(boolean celebrate){
        int done=currentSession.checked(),total=currentSession.planned();
        sessionCount.setText(total==0?"No sets planned":done+" / "+total+" sets checked  ·  "+(100*done/total)+"%");
        sessionBar.setMax(Math.max(1,total));
        if(android.animation.ValueAnimator.areAnimatorsEnabled())sessionBar.setProgress(done,true);
        else sessionBar.setProgress(done);
        sessionBar.setContentDescription(done+" of "+total+" planned sets checked");
        sessionPraise.setText(currentSession.celebration());
        sessionPraise.setVisibility(currentSession.complete()?View.VISIBLE:View.GONE);
        sessionFinish.setEnabled(done>0);sessionFinish.setAlpha(done>0?1:.48f);
        if(celebrate&&currentSession.complete()){
            sessionPraise.announceForAccessibility(currentSession.celebration());
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                sessionPraise.setAlpha(.40f);sessionPraise.setScaleX(.96f);sessionPraise.setScaleY(.96f);
                sessionPraise.animate().alpha(1).scaleX(1).scaleY(1).setDuration(210).start();
            }
        }
    }
    private void watchDraft(EditText view,Runnable update){
        view.addTextChangedListener(new android.text.TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){update.run();storeSession();}
            @Override public void afterTextChanged(android.text.Editable e){}
        });
    }
    private void changePlanned(SessionPlan.Slot slot,int count){
        if(slot.planned==count)return;
        Runnable change=()->{slot.setPlanned(count);if(storeSession())redrawSession();};
        if(count==2&&slot.done(2)){
            new AlertDialog.Builder(this).setTitle("Remove a checked set?")
                .setMessage("Set 3 will no longer be part of this session.")
                .setNegativeButton("Cancel",null).setPositiveButton("Remove set",(d,w)->change.run()).show();
        }else change.run();
    }
    private void removeSessionExercise(SessionPlan.Slot slot){
        Runnable remove=()->{currentSession.slots.remove(slot);if(storeSession())redrawSession();};
        if(slot.done()>0){
            new AlertDialog.Builder(this).setTitle("Remove "+slot.title+"?")
                .setMessage("Its checked sets will not be recorded.").setNegativeButton("Cancel",null)
                .setPositiveButton("Remove",(d,w)->remove.run()).show();
        }else remove.run();
    }
    private java.util.LinkedHashSet<String> sessionCatalog(){
        java.util.LinkedHashSet<String> names=new java.util.LinkedHashSet<>();
        appendRoutineNames(names,day);
        for(SessionCatalog.Group group:SessionCatalog.forDay(day))
            java.util.Collections.addAll(names,group.exercises);
        return names;
    }
    private void appendRoutineNames(java.util.Set<String> names,int dayIndex){
        JSONObject d=routine.optJSONObject(DAYS[dayIndex]);if(d==null)return;
        JSONArray exercises=d.optJSONArray("exercises");if(exercises==null)return;
        for(int i=0;i<exercises.length();i++){
            JSONObject exercise=exercises.optJSONObject(i);
            if(exercise!=null&&tutorialLinks.has(exercise.optString("name")))names.add(exercise.optString("name"));
        }
    }
    private void fillSession(int n){
        if(currentSession.slots.size()>=n){notice("You already have "+currentSession.slots.size()+" exercises.");return;}
        try{
            for(String name:sessionCatalog()){
                if(currentSession.slots.size()>=n)break;
                if(!currentSession.contains(name))currentSession.add(name);
            }
            if(storeSession())redrawSession();
        }catch(Exception e){notice("Could not add suggestions.");}
    }
    private void showExerciseChoices(){
        SessionCatalog.Group[] groups=SessionCatalog.forDay(day);
        SessionCatalog.Group active=groups[0];
        for(SessionCatalog.Group group:groups)if(group.title.equals(exerciseGroup))active=group;
        LinearLayout picker=card(content);
        add(picker,label("Choose your exercises",20,WHITE,true),5);
        add(picker,label("Pick any 3, or make it 4. No preset is required. Your draft is for "
            +sessionDate.format(DISPLAY)+".",14,MUTED,false),8);
        add(picker,label(currentSession.slots.size()+" selected",14,ACID,true),5);
        if(!showingSession)
            add(picker,button("Open session to log sets",false,()->{showingSession=true;show();}),8);
        for(SessionCatalog.Group group:groups){
            add(picker,button(group.title,group==active,()->{exerciseGroup=group.title;redrawSession();}),4);
        }
        add(picker,kicker(active.title.toUpperCase(Locale.ROOT)),8);
        for(String name:active.exercises){
            boolean selected=currentSession.contains(name);
            LinearLayout choice=column();
            add(choice,label(name,16,WHITE,true),5);
            LinearLayout actions=row();
            JSONObject form=findExerciseGuide(name);
            String video=tutorialLinks.optString(name);
            equal(actions,button(form!=null?"Form photos":video.matches("[A-Za-z0-9_-]{11}")?"Form video":"Find form video",
                false,()->{if(form!=null)guide(form);else openVideo(name,video);}));
            TextView addExercise=button(selected?"Added":"＋ Add",!selected,()->{
                try{
                    if(currentSession.contains(name))return;
                    if(currentSession.slots.size()>=SessionPlan.MAX_EXERCISES){
                        notice("This session already has "+SessionPlan.MAX_EXERCISES+" exercises.");return;
                    }
                    currentSession.add(name);
                    if(storeSession())redrawSession();
                    else currentSession=loadSession(sessionDate);
                }catch(Exception e){notice(e.getMessage());}
            });
            addExercise.setContentDescription(selected?name+" added":"Add "+name);
            addExercise.setEnabled(!selected);
            equal(actions,addExercise);
            add(choice,actions,0);
            add(picker,choice,10);
        }
    }
    private JSONObject findExerciseGuide(String name){
        for(String key:DAYS){
            JSONObject routineDay=routine.optJSONObject(key);
            if(routineDay==null)continue;
            JSONArray exercises=routineDay.optJSONArray("exercises");
            if(exercises==null)continue;
            for(int i=0;i<exercises.length();i++){
                JSONObject exercise=exercises.optJSONObject(i);
                if(exercise!=null&&name.equals(exercise.optString("name"))&&exercise.has("img"))return exercise;
            }
        }
        return null;
    }
    private void finishSession(){
        try{
            final JSONArray batch=currentSession.ledgerEntries();
            final int n=currentSession.checked(),total=currentSession.planned();
            final LocalDate date=currentSession.date;
            final Runnable commit=()->{
                try{
                    JSONArray next=SessionPlan.appendOnce(entries,batch);
                    JSONObject nextDrafts=new JSONObject(sessionDrafts.toString());
                    nextDrafts.remove(date.toString());
                    boolean committed=prefs.edit().putString("entries",next.toString())
                        .putString("session_plans",nextDrafts.toString()).commit();
                    if(!committed)throw new IOException("Local session save failed.");
                    entries=next;sessionDrafts=nextDrafts;historyDate=date;
                    showingSession=false;tab=2;showProgress=false;localChange();show();
                    notice("Saved "+n+" completed set"+(n==1?"":"s")+".");
                }catch(Exception e){notice("Couldn't save the session. Your draft is still here.");}
            };
            if(n==total)commit.run();
            else new AlertDialog.Builder(this).setTitle("Save this partial session?")
                .setMessage(n+" of "+total+" planned sets are checked. Only the checked sets will be logged. This will clear the draft.")
                .setNegativeButton("Keep checking",null).setPositiveButton("Save checked sets",(d,w)->commit.run()).show();
        }catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Couldn't prepare this session.");}
    }
    private void openVideo(String name,String tutorial){
        Uri.Builder b=new Uri.Builder().scheme("https").authority("www.youtube.com");
        Uri uri=tutorial.matches("[A-Za-z0-9_-]{11}")?b.appendPath("watch").appendQueryParameter("v",tutorial).build():
            b.appendPath("results").appendQueryParameter("search_query",name+" proper form tutorial").build();
        try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}
        catch(Exception e){notice("No app is available to open YouTube.");}
    }
    private void guide(JSONObject ex){
        LinearLayout pane=column();pane.setPadding(dp(16),dp(8),dp(16),dp(10));
        add(pane,label(ex.optString("target"),14,ACID,true),7);
        add(pane,label(ex.optString("cue"),15,WHITE,false),8);
        JSONArray img=ex.optJSONArray("img");
        String folder=img!=null?img.optString(0):"hinge";
        for(int i=0;i<2;i++){
            try(InputStream in=getAssets().open("guides/"+folder+"-"+i+".jpg")){
                Bitmap image=BitmapFactory.decodeStream(in);
                ImageView im=new ImageView(this);im.setImageBitmap(image);im.setAdjustViewBounds(true);
                String caption=img!=null?img.optString(i+1):(i==0?"Stand tall":"Hips back");
                im.setContentDescription(ex.optString("name")+" — "+caption);
                add(pane,im,4);
                add(pane,label(caption,14,MUTED,true),8);
            }catch(Exception ignored){}
        }
        add(pane,label(img!=null?"Exercise images: Free Exercise DB.":"Hinge diagram from your workout page.",12,MUTED,false),0);
        ScrollView sc=new ScrollView(this);sc.addView(pane);
        new AlertDialog.Builder(this).setTitle(ex.optString("name")).setView(sc).setPositiveButton("Done",null).show();
    }
    private void exerciseDialog(JSONObject ex,JSONObject existing){
        String name=existing!=null?existing.optString("title"):ex.optString("name");
        LinearLayout pane=column();pane.setPadding(dp(20),dp(8),dp(20),0);
        LinearLayout rows=column();add(pane,rows,4);
        java.util.ArrayList<EditText[]> fields=new java.util.ArrayList<>();
        Runnable append=()->{
            if(fields.size()>=100){notice("Maximum 100 sets");return;}
            LinearLayout line=row(),left=column(),right=column();
            equal(line,left);equal(line,right);
            int n=fields.size();
            EditText reps=field(left,"Set "+(n+1)+" • reps",existing==null?"":existing.optString("reps"),true,false);
            EditText weight=field(right,"Kg (optional)",existing==null?"":existing.optString("weight"),true,true);
            fields.add(new EditText[]{reps,weight});add(rows,line,5);
        };
        for(int k=0;k<(existing==null?1:existing.optInt("sets",1));k++)append.run();
        LinearLayout controls=row();equal(controls,button("+ Add set",false,append));
        equal(controls,button("Undo last",false,()->{if(fields.size()>1){rows.removeViewAt(fields.size()-1);fields.remove(fields.size()-1);}}));
        add(pane,controls,5);
        EditText notes=field(pane,"Notes (optional)",existing==null?"":existing.optString("note"),false,false);
        LocalDate[] date={dateOf(existing==null?"":existing.optString("date"),LocalDate.now())};
        TextView dateBtn=button(date[0].format(DISPLAY),false,()->{});
        dateBtn.setOnClickListener(v->pickDate(date[0],d->{date[0]=d;dateBtn.setText(d.format(DISPLAY));}));
        add(pane,dateBtn,5);
        ScrollView sc=new ScrollView(this);sc.addView(pane);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(name).setView(sc).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            try{
                JSONArray batch=new JSONArray();
                for(int k=0;k<fields.size();k++){
                    EditText[] pair=fields.get(k);
                    int reps=whole(value(pair[0]),1,1000);
                    String kg=value(pair[1]);
                    if(!kg.isEmpty())kg=number(kg,0,1000);
                    JSONObject item=baseEntry(k==0&&existing!=null?existing.optString("id"):"","exercise",name,date[0]);
                    String note=(fields.size()>1?"Set "+(k+1)+" of "+fields.size()+"  ":"")+value(notes);
                    item.put("sets",1).put("reps",reps).put("weight",kg).put("note",limit(note,500));
                    item.put("updatedAt",SyncRecords.nowAfter(SyncRecords.version(k==0?existing:null)));
                    batch.put(item);
                }
                write(SyncRecords.merge(entries,batch));localChange();dialog.dismiss();notice("Saved "+fields.size()+" sets on phone");
                if(tab==2)show();
            }catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Could not save this workout.");}
        }));
        dialog.show();
    }
    private void food(){
        heading("02  /  FUEL",mealId.isEmpty()?"Log a meal":"Edit meal","Enter your meal manually or estimate from a photo.");
        LinearLayout photo=card(content);
        if(bitmap!=null){
            ImageView preview=new ImageView(this);preview.setImageBitmap(bitmap);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
            preview.setContentDescription("Selected meal photo");preview.setBackground(background(PANEL,11,LINE));preview.setClipToOutline(true);
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(MATCH,dp(176));pp.bottomMargin=dp(10);photo.addView(preview,pp);
        }else{
            add(photo,label("Meal photo (optional)",16,WHITE,true),4);
            add(photo,label("Photos are never saved with your meal.",13,MUTED,false),9);
        }
        String target=EstimateClient.target(prefs);
        if(!target.isEmpty()){
            boolean auto=PhotoConsent.enabled(target,prefs.getString(PhotoConsent.KEY,""));
            add(photo,button(auto?"Camera estimates on • Settings":"Set up automatic estimates",false,this::estimatorSettings),5);
            add(photo,label(auto?"New camera shots send a resized photo to "+java.net.URI.create(target).getAuthority()+". Review before saving.":"Only tapping Estimate sends a photo.",12,MUTED,false),7);
        }
        LinearLayout photoButtons=row();
        equal(photoButtons,button("Take photo",false,this::camera));
        equal(photoButtons,button("Choose photo",false,this::picker));
        add(photo,photoButtons,bitmap!=null?5:0);
        if(bitmap!=null)add(photo,button("Remove photo",false,()->{pullMeal();clearPhoto();show();}),0);
        LinearLayout form=card(content);
        mealDish=field(form,"Dish",dish,false,false);
        mealPortion=field(form,"Portion / ingredients (optional)",portion,false,false);
        mealCalories=field(form,"Calories (kcal, optional)",calories,true,true);
        mealProtein=field(form,"Protein (g, optional)",protein,true,true);
        if(!question.isEmpty()){
            add(form,label(question,16,ACID,true),4);
            mealAnswer=field(form,"Your answer",answer,false,false);
        }
        if(!estimateNote.isEmpty())add(form,label(estimateNote,13,MUTED,false),8);
        if(bitmap!=null){
            String endpoint=prefs.getString("estimate_endpoint","");
            if(endpoint.isEmpty()&&prefs.getString("sync_site","").isEmpty()){
                add(form,button("Set up optional photo AI",false,this::estimatorSettings),7);
            }else{
                TextView bt=button(requesting?"Estimating…":question.isEmpty()?"Estimate from photo":"Send clarification",false,this::estimate);
                bt.setEnabled(!requesting);if(requesting)bt.setAlpha(.55f);
                add(form,bt,7);
                add(form,label("Only sends the resized photo and meal details to your configured private server.",12,MUTED,false),8);
            }
        }
        add(form,button(mealDate.format(DISPLAY),false,()->{pullMeal();pickDate(mealDate,d->{mealDate=d;show();});}),8);
        add(form,button("Save meal",true,this::saveMeal),0);
        if(!mealId.isEmpty())add(form,button("Cancel edit",false,()->{resetMeal();tab=2;show();}),4);
    }
    private void estimate(){estimate("");}
    private void estimate(String approved){
        final boolean automatic=!approved.isEmpty();
        if(requesting||photoJpeg==null)return;
        pullMeal();
        if(!question.isEmpty()&&answer.isEmpty()){notice("Answer the question, or enter the numbers manually.");return;}
        final byte[] bytes=photoJpeg;final String n=dish,p=portion,a=answer;
        final String previousCalories=calories,previousProtein=protein;
        requesting=true;show();
        new Thread(()->{
            try{
                JSONObject resp=EstimateClient.request(prefs,bytes,automatic?"":limit(n,180),automatic?"":limit(p,220),automatic?"":limit(a,300),approved);
                String q=limit(resp.optString("question","").trim(),360);
                String newCal="",newProtein="",newDish="",newPortion="",newNote="";
                if(q.isEmpty()){
                    newCal=number(resp.optString("calories_kcal",""),0,20000);
                    newProtein=number(resp.optString("protein_g",""),0,1000);
                    newDish=limit(resp.optString("dish",n).trim(),120);
                    newPortion=limit(resp.optString("portion",p).trim(),180);
                    newNote=limit(resp.optString("note","").trim(),480);
                }
                String dc=newCal,pr=newProtein,di=newDish,po=newPortion,no=newNote;
                runOnUiThread(()->{
                    if(photoJpeg!=bytes||isFinishing()||isDestroyed())return;
                    requesting=false;
                    pullMeal();
                    if(!q.isEmpty()){question=q;answer="";}
                    else{
                        if(dish.equals(n)&&!di.isEmpty())dish=di;
                        if(portion.equals(p)&&!po.isEmpty())portion=po;
                        if(calories.equals(previousCalories))calories=dc;
                        if(protein.equals(previousProtein))protein=pr;
                        question="";answer="";
                        estimateNote="Estimated, not measured. Review the portion before saving."+(no.isEmpty()?"":" "+no);
                    }
                    show();
                });
            }catch(Exception e){runOnUiThread(()->{
                if(photoJpeg!=bytes||isFinishing()||isDestroyed())return;
                requesting=false;
                pullMeal();show();
                notice(e instanceof IllegalStateException?e.getMessage():"No estimate received. Check your connection or keep logging manually.");
            });}
        },"workout-estimate").start();
    }
    private void saveMeal(){
        pullMeal();
        try{
            if(dish.trim().isEmpty())throw new IllegalArgumentException("Enter a dish name.");
            JSONObject j=baseEntry(mealId,"meal",limit(dish,120),mealDate);
            j.put("portion",limit(portion,180));
            j.put("calories",calories.isEmpty()?"":number(calories,0,20000));
            j.put("protein",protein.isEmpty()?"":number(protein,0,1000));
            j.put("note",limit(estimateNote,500));save(j);
            historyDate=mealDate;resetMeal();tab=2;showProgress=false;show();notice("Meal saved");
        }catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Could not save this meal.");}
    }
    private void pullMeal(){
        if(mealDish==null)return;
        dish=value(mealDish);portion=value(mealPortion);calories=value(mealCalories);protein=value(mealProtein);
        if(mealAnswer!=null)answer=value(mealAnswer);
    }
    private void clearPhoto(){photoGeneration++;requesting=false;bitmap=null;photoJpeg=null;question="";answer="";}
    private void resetMeal(){
        dish=portion=calories=protein=estimateNote=mealId="";mealDate=LocalDate.now();clearPhoto();
    }
    private void editMeal(JSONObject j){
        resetMeal();mealId=j.optString("id");dish=j.optString("title");portion=j.optString("portion");
        calories=j.optString("calories");protein=j.optString("protein");estimateNote=j.optString("note");
        mealDate=dateOf(j.optString("date"),LocalDate.now());tab=1;show();
    }
    private void history(){
        heading("03  /  REVIEW","Your history","See daily entries or check how your habits change over time.");
        if(!prefs.getString("sync_site","").isEmpty()){
            LinearLayout syncRow=row();
            add(content,syncRow,8);
            TextView status=label(syncing?"Syncing…":syncStatus.isEmpty()?"Manual sync • Tap to exchange logs":syncStatus,13,MUTED,false);
            syncRow.addView(status,new LinearLayout.LayoutParams(0,WRAP,1));
            TextView action=button("Sync now",false,this::syncNow);action.setEnabled(!syncing);
            syncRow.addView(action,new LinearLayout.LayoutParams(WRAP,WRAP));
        }
        else add(content,button("Phone only • Set up cloud sync",false,this::cloudSettings),8);
        LinearLayout views=row();
        equal(views,button("Daily log",!showProgress,()->{showProgress=false;show();}));
        equal(views,button("Progress",showProgress,()->{showProgress=true;show();}));
        add(content,views,10);
        if(showProgress){progress();return;}
        LinearLayout dates=row();
        dates.addView(button("‹",false,()->{historyDate=historyDate.minusDays(1);show();}),new LinearLayout.LayoutParams(dp(50),dp(47)));
        equal(dates,button(historyDate.format(DISPLAY),false,()->pickDate(historyDate,d->{historyDate=d;show();})));
        dates.addView(button("›",false,()->{historyDate=historyDate.plusDays(1);show();}),new LinearLayout.LayoutParams(dp(50),dp(47)));
        add(content,dates,7);
        LinearLayout dayShortcuts=row();
        equal(dayShortcuts,button("Yesterday",false,()->{historyDate=LocalDate.now().minusDays(1);show();}));
        equal(dayShortcuts,button("Today",false,()->{historyDate=LocalDate.now();show();}));
        add(content,dayShortcuts,7);
        LinearLayout entryActions=row();
        equal(entryActions,button("Log meal",false,()->{resetMeal();mealDate=historyDate;tab=1;show();}));
        equal(entryActions,button("Log sleep",true,()->sleepDialog(historyDate,sleepEntry(historyDate))));
        equal(entryActions,button("Log cardio",false,()->cardioDialog(historyDate,null)));
        add(content,entryActions,12);
        scoreCard(historyDate,collectTrends(),goals());
        ArrayList<JSONObject> list=new ArrayList<>(); int mealCount=0,unestimated=0;
        double kcal=0,proteinTotal=0; boolean hasKcal=false,hasProtein=false;
        for(int i=entries.length()-1;i>=0;i--){
            JSONObject j=entries.optJSONObject(i);if(j==null||j.optBoolean("deleted")||!historyDate.toString().equals(j.optString("date")))continue;
            list.add(j);
            if("meal".equals(j.optString("type"))){
                mealCount++;
                String c=j.optString("calories"),p=j.optString("protein");
                if(!c.isEmpty()){kcal+=Double.parseDouble(c);hasKcal=true;}else unestimated++;
                if(!p.isEmpty()){proteinTotal+=Double.parseDouble(p);hasProtein=true;}
            }
        }
        if(mealCount>0){
            LinearLayout total=card(content);
            add(total,label("Logged meal totals",15,ACID,true),4);
            String k=hasKcal?display(kcal)+" kcal":"Calories not entered";
            String p=hasProtein?display(proteinTotal)+" g protein":"Protein not entered";
            add(total,label(k+"  ·  "+p,17,WHITE,true),3);
            if(unestimated>0)add(total,label(unestimated+" meal"+(unestimated==1?"":"s")+" without a calorie value; totals are incomplete.",13,MUTED,false),0);
        }
        if(list.isEmpty()){
            LinearLayout c=card(content);add(c,label("Nothing logged for this date",17,WHITE,true),6);
            add(c,label("Choose another date, or log a workout, meal or sleep entry.",14,MUTED,false),0);
            return;
        }
        for(JSONObject j:list){
            boolean isMeal="meal".equals(j.optString("type")),isSleep="sleep".equals(j.optString("type")),isCardio="cardio".equals(j.optString("activityType"));
            LinearLayout c=card(content);
            add(c,label(isMeal?"MEAL":isSleep?"SLEEP":isCardio?"CARDIO":"WORKOUT",12,ACID,true),4);
            add(c,label(j.optString("title"),18,WHITE,true),5);
            String extra;
            if(isMeal){
                String p=j.optString("portion");
                String k=j.optString("calories");
                String pro=j.optString("protein");
                extra=join(p,k.isEmpty()?"":k+" kcal",pro.isEmpty()?"":pro+" g protein");
            }else if(isSleep){
                extra=j.optString("hours")+" hours";
            }else if(isCardio){
                extra=j.optInt("cardioMinutes")+" min  ·  "+j.optString("intensity","moderate");
            }else{
                String w=j.optString("weight");
                extra=j.optInt("sets")+(j.optInt("sets")==1?" set × ":" sets × ")+j.optInt("reps")+" reps"+(w.isEmpty()?"":"  ·  "+w+" kg");
            }
            if(!extra.isEmpty())add(c,label(extra,14,MUTED,false),7);
            String note=j.optString("note");
            if(!note.isEmpty())add(c,label(note,13,MUTED,false),8);
            LinearLayout row=row();
            equal(row,button("Edit",false,()->{if(isMeal)editMeal(j);else if(isSleep)sleepDialog(historyDate,j);else if(isCardio)cardioDialog(historyDate,j);else exerciseDialog(null,j);}));
            equal(row,button("Delete",false,()->confirmDelete(j)));
            add(c,row,0);
        }
    }
    private JSONObject sleepEntry(LocalDate d){
        for(int i=entries.length()-1;i>=0;i--){
            JSONObject j=entries.optJSONObject(i);
            if(j!=null&&!j.optBoolean("deleted")&&"sleep".equals(j.optString("type"))&&d.toString().equals(j.optString("date")))return j;
        }
        return null;
    }
    private void sleepDialog(LocalDate date,JSONObject existing){
        LinearLayout pane=column();pane.setPadding(dp(20),dp(8),dp(20),0);
        add(pane,label("Use the date you woke up. Save total hours slept.",14,MUTED,false),8);
        EditText hours=field(pane,"Total sleep (hours)",existing==null?"":existing.optString("hours"),true,true);
        EditText notes=field(pane,"Sleep note (optional)",existing==null?"":existing.optString("note"),false,false);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Sleep · "+date.format(DISPLAY)).setView(pane)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            try{
                JSONObject e=baseEntry(existing==null?"sleep_"+date:existing.optString("id"),"sleep","Sleep",date);
                e.put("hours",number(value(hours),0,24)).put("note",limit(value(notes),500));
                save(e);dialog.dismiss();show();notice("Sleep saved");
            }catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Could not save sleep.");}
        }));
        dialog.show();
    }
    private void cardioDialog(LocalDate initial,JSONObject existing){
        LinearLayout p=column();p.setPadding(dp(20),dp(8),dp(20),0);
        EditText name=field(p,"Activity",existing==null?"":existing.optString("title"),false,false);
        name.setHint("Walk, cycle or other");
        EditText duration=field(p,"Minutes (0 if you did none)",existing==null?"":existing.optString("cardioMinutes"),true,false);
        TextView intensityLabel=label("Effort (self-reported)",13,MUTED,true);add(p,intensityLabel,4);
        final String[] levels={"easy","moderate","hard"};
        Spinner intensity=new Spinner(this);
        ArrayAdapter<String> choices=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,levels);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        intensity.setAdapter(choices);intensity.setContentDescription("Cardio effort");
        int level=existing==null?1:Arrays.asList(levels).indexOf(existing.optString("intensity","moderate"));
        intensity.setSelection(Math.max(0,level));intensity.setMinimumHeight(dp(48));add(p,intensity,8);
        EditText notes=field(p,"Notes (optional)",existing==null?"":existing.optString("note"),false,false);
        LocalDate[] date={initial};
        TextView dateBtn=button(initial.format(DISPLAY),false,()->{});
        dateBtn.setOnClickListener(v->pickDate(date[0],d->{date[0]=d;dateBtn.setText(d.format(DISPLAY));}));
        add(p,dateBtn,4);
        ScrollView sc=new ScrollView(this);sc.addView(p);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Log cardio").setView(sc)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(a->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try{
                int min=whole(value(duration),0,600);
                String title=limit(value(name),160);
                if(title.isEmpty()){if(min==0)title="No cardio";else throw new IllegalArgumentException("Enter an activity name.");}
                JSONObject item=baseEntry(existing==null?"":existing.optString("id"),"exercise",title,date[0]);
                item.put("activityType","cardio").put("cardioMinutes",min)
                    .put("intensity",levels[intensity.getSelectedItemPosition()]).put("note",limit(value(notes),500));
                save(item);historyDate=date[0];dialog.dismiss();show();notice("Cardio saved");
            }catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Could not save cardio.");}
        }));
        dialog.show();
    }
    private DailyTrends.Goals goals(){
        return new DailyTrends.Goals(prefs.getInt("goal_sets",8),prefs.getInt("goal_cardio",25),
            prefs.getFloat("goal_sleep",8f),prefs.getInt("goal_calories",0),prefs.getInt("goal_rest",64));
    }
    private void editGoals(){
        DailyTrends.Goals g=goals();
        LinearLayout p=column();p.setPadding(dp(20),dp(8),dp(20),0);
        add(p,label("These are editable personal targets, not recommendations. Use 0 to turn a target off. Rest days are unscored. Targets stay on this device.",14,MUTED,false),10);
        EditText strength=field(p,"Strength sets per training day",String.valueOf(g.sets),true,false);
        EditText cardio=field(p,"Cardio minutes per training day",String.valueOf(g.cardio),true,false);
        EditText sleep=field(p,"Sleep hours",display(g.sleep),true,true);
        EditText kcal=field(p,"Calorie chart target (optional)",String.valueOf(g.calories),true,false);
        add(p,kicker("PLANNED REST DAYS"),6);
        CheckBox[] checks=new CheckBox[7];
        for(int i=0;i<7;i++){
            CheckBox box=new CheckBox(this);box.setText(SHORT_DAYS[i]);box.setChecked((g.restMask&(1<<i))!=0);
            checks[i]=box;add(p,box,0);
        }
        ScrollView sc=new ScrollView(this);sc.addView(p);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Personal targets").setView(sc)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            try{
                int mask=0;
                for(int i=0;i<7;i++)if(checks[i].isChecked())mask|=1<<i;
                int a=whole(value(strength),0,100),b=whole(value(cardio),0,600),c=whole(value(kcal),0,20000);
                float d=Float.parseFloat(number(value(sleep),0,24));
                prefs.edit().putInt("goal_sets",a).putInt("goal_cardio",b).putInt("goal_calories",c)
                    .putFloat("goal_sleep",d).putInt("goal_rest",mask).apply();
                dialog.dismiss();show();
            }catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Couldn't save targets.");}
        }));
        dialog.show();
    }
    private DailyTrends collectTrends(){
        DailyTrends m=new DailyTrends();
        for(int i=0;i<entries.length();i++){
            JSONObject j=entries.optJSONObject(i);if(j==null||j.optBoolean("deleted"))continue;
            LocalDate date=dateOf(j.optString("date"),null);
            if(date==null)continue;
            switch(j.optString("type")){
                case "meal":{
                    Double cal=metric(j.optString("calories"));if(cal!=null)m.sum(DailyTrends.Metric.CALORIES,date,cal);break;
                }
                case "exercise":
                    if("cardio".equals(j.optString("activityType"))){
                        if(j.has("cardioMinutes"))m.sum(DailyTrends.Metric.CARDIO,date,j.optInt("cardioMinutes"));
                    }else{
                        m.sum(DailyTrends.Metric.SETS,date,j.optInt("sets"));
                        Double weight=metric(j.optString("weight"));
                        if(weight!=null)m.sum(DailyTrends.Metric.VOLUME,date,weight*j.optInt("sets")*j.optInt("reps"));
                    }break;
                case "sleep":{
                    Double h=metric(j.optString("hours"));if(h!=null)m.put(DailyTrends.Metric.SLEEP,date,h);break;
                }
            }
        }
        return m;
    }
    private void scoreCard(LocalDate date,DailyTrends m,DailyTrends.Goals g){
        DailyTrends.Score score=m.score(g,date);
        LinearLayout c=card(content);
        add(c,kicker("DAILY HABIT SCORE"),5);
        String title=score.rest?"Planned rest":score.points!=null?score.points+" / 100":score.components==0?"No targets enabled":"Not scored yet";
        add(c,label(title,32,WHITE,true),4);
        String coverage=score.rest?"Rest is not scored. Your sleep log still appears below.":score.components==0?
            "Choose the goals you want to track.":score.reported+" of "+score.components+" goals have logs for "+date.format(DISPLAY)+".";
        add(c,label(coverage,13,MUTED,false),10);
        for(DailyTrends.Metric x:new DailyTrends.Metric[]{DailyTrends.Metric.SETS,DailyTrends.Metric.CARDIO,DailyTrends.Metric.SLEEP}){
            Double target=g.target(x),value=m.get(x,date);
            String status=score.rest&&x!=DailyTrends.Metric.SLEEP?"Rest day":value==null?"Not logged":display(value)+" "+units(x);
            if(target!=null&&!(score.rest&&x!=DailyTrends.Metric.SLEEP))status+=" / "+display(target)+" "+units(x);
            add(c,label(metricTitle(x)+"   ·   "+status,14,WHITE,false),4);
        }
        add(c,label("Each enabled goal counts equally. Each contribution is capped at 100%; missing logs never count as zero. This measures logged habits, not health or fitness.",13,MUTED,false),7);
        add(c,button("Edit personal targets",false,this::editGoals),0);
    }
    private String metricTitle(DailyTrends.Metric x){
        switch(x){case SETS:return "Strength sets";case VOLUME:return "Weighted volume";case CARDIO:return "Cardio";case SLEEP:return "Sleep";default:return "Logged calories";}
    }
    private String units(DailyTrends.Metric x){
        switch(x){case SETS:return "sets";case VOLUME:return "kg";case CARDIO:return "min";case SLEEP:return "h";default:return "kcal";}
    }
    private static Double metric(String s){
        if(s.isEmpty())return null;
        try{double d=Double.parseDouble(s);return Double.isFinite(d)?d:null;}catch(Exception e){return null;}
    }
    private void progress(){
        LinearLayout ranges=row();
        for(int days:new int[]{7,30,56,90}){
            equal(ranges,button(days+" days",days==progressDays,()->{progressDays=days;show();}));
        }
        add(content,ranges,9);
        LocalDate today=LocalDate.now();
        LocalDate end=historyDate.isBefore(today.minusDays(progressDays-1))||historyDate.isAfter(today)?historyDate:today;
        LocalDate start=end.minusDays(progressDays-1);
        DailyTrends m=collectTrends(); DailyTrends.Goals g=goals();
        LinearLayout dates=row();
        dates.addView(button("‹",false,()->chartDate(historyDate.minusDays(1))),new LinearLayout.LayoutParams(dp(45),dp(48)));
        equal(dates,button(historyDate.format(DISPLAY),false,()->pickDate(historyDate,this::chartDate)));
        dates.addView(button("›",false,()->chartDate(historyDate.plusDays(1))),new LinearLayout.LayoutParams(dp(45),dp(48)));
        add(content,dates,6);
        add(content,label("Choose a date or tap a bar. Blank = not logged. A dot at the baseline = logged zero.",13,MUTED,false),12);
        for(DailyTrends.Metric x:DailyTrends.Metric.values()){
            LinearLayout box=card(content);
            add(box,kicker("DAY BY DAY"),4);
            add(box,label(metricTitle(x),21,WHITE,true),4);
            Double v=m.get(x,historyDate),change=m.delta(x,historyDate),target=g.target(x);
            String value=v==null?"Not logged":display(v)+" "+units(x);
            String diff=change==null?"No previous-day comparison":(change>0?"+":"")+display(change)+" "+units(x)+" vs previous day";
            add(box,label(value+"  ·  "+diff,14,ACID,false),5);
            DailyGraph graph=new DailyGraph(this,metricTitle(x),m.maps.get(x),start,progressDays,historyDate,target,this::chartDate);
            LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(MATCH,dp(109));gp.bottomMargin=dp(5);box.addView(graph,gp);
            if(target!=null)add(box,label("Dashed line: personal target, "+display(target)+" "+units(x),12,MUTED,false),3);
            if(x==DailyTrends.Metric.VOLUME)add(box,label("Sets × reps × entered weight. Only entries with a weight contribute.",12,MUTED,false),0);
            if(x==DailyTrends.Metric.CALORIES)add(box,label("Only calories you entered are counted. An incomplete food log is not your total intake.",12,MUTED,false),0);
        }
        scoreCard(historyDate,m,g);
        ProgressMetrics summary=new ProgressMetrics(end,progressDays);
        Map<LocalDate,Double> nights=new LinkedHashMap<>();
        for(int i=0;i<entries.length();i++){
            JSONObject j=entries.optJSONObject(i);
            if(j==null||j.optBoolean("deleted"))continue;
            LocalDate d=dateOf(j.optString("date"),null);
            if(!summary.includes(d))continue;
            String type=j.optString("type");
            if("meal".equals(type))summary.meal(d,metric(j.optString("calories")),metric(j.optString("protein")));
            if("exercise".equals(type)&&!"cardio".equals(j.optString("activityType")))
                summary.workout(d,j.optString("title"),j.optInt("sets"),j.optInt("reps"),metric(j.optString("weight")));
            if("sleep".equals(type)){Double h=metric(j.optString("hours"));if(h!=null)nights.put(d,h);}
        }
        for(Map.Entry<LocalDate,Double> n:nights.entrySet())summary.sleep(n.getKey(),n.getValue());
        LinearLayout totals=card(content);
        add(totals,kicker("WINDOW SUMMARY"),5);
        add(totals,label(summary.trainingDays.size()+" training days  ·  "+summary.sets+" sets",15,WHITE,true),5);
        add(totals,label(summary.mealsWithCalories+" of "+summary.mealCount+" meals have calorie values.",13,MUTED,false),4);
        if(!summary.calorieDays.isEmpty())
            add(totals,label(display(summary.kcal/summary.calorieDays.size())+" kcal average per day with calorie entries.",13,MUTED,false),4);
        if(!summary.proteinDays.isEmpty())
            add(totals,label(display(summary.protein/summary.proteinDays.size())+" g protein average per day with protein entries.",13,MUTED,false),4);
        if(summary.sleepNights>0)
            add(totals,label(display(summary.sleepHours/summary.sleepNights)+" h sleep average across "+summary.sleepNights+" logged nights.",13,MUTED,false),4);
        if(!summary.bestWeight.isEmpty()){
            add(totals,label("Best recorded weights",15,WHITE,true),5);
            for(Map.Entry<String,Double> best:summary.bestWeight.entrySet())
                add(totals,label(best.getKey()+"  ·  "+display(best.getValue())+" kg",13,MUTED,false),4);
        }
    }
    private void chartDate(LocalDate date){
        restoreScroll=pageScroll==null?0:pageScroll.getScrollY();historyDate=date;show();
    }
    private String join(String... strings){
        return String.join("  ·  ",Arrays.stream(strings).filter(x->!x.isEmpty()).toArray(String[]::new));
    }
    private static String display(double n){
        return java.math.BigDecimal.valueOf(n).setScale(1,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private JSONObject baseEntry(String id,String kind,String title,LocalDate date)throws Exception{
        return new JSONObject().put("id",id.isEmpty()?UUID.randomUUID().toString():id)
            .put("type",kind).put("title",title).put("date",date.toString());
    }
    private void save(JSONObject entry)throws Exception{
        JSONArray next=new JSONArray();boolean replaced=false;
        for(int i=0;i<entries.length();i++){
            JSONObject each=entries.optJSONObject(i);if(each==null)continue;
            if(each.optString("id").equals(entry.optString("id"))){
                entry.put("updatedAt",SyncRecords.nowAfter(SyncRecords.version(each)));next.put(entry);replaced=true;
            }else next.put(each);
        }
        if(!replaced){entry.put("updatedAt",SyncRecords.nowAfter(SyncRecords.LEGACY));next.put(entry);}
        write(next);localChange();
    }
    private void write(JSONArray next)throws Exception{
        if(!prefs.edit().putString("entries",next.toString()).commit())throw new IOException("Local save failed");
        entries=next;
    }
    private void confirmDelete(JSONObject j){
        new AlertDialog.Builder(this).setTitle("Delete this entry?")
            .setMessage(j.optString("title")+" will be removed from this phone. Sync now also sends this deletion to your website.")
            .setNegativeButton("Cancel",null).setPositiveButton("Delete",(dialog,w)->{
                try{
                    JSONObject deleted=new JSONObject().put("id",j.getString("id")).put("type",j.getString("type")).put("deleted",true);
                    save(deleted);show();notice("Entry deleted");
                }catch(Exception e){notice("Couldn't delete that entry.");}
            }).show();
    }
    private void settings(){
        pullMeal();
        new AlertDialog.Builder(this).setTitle("Workout settings")
            .setItems(new String[]{"Optional photo AI","Private website & cloud sync","Personal targets"},(d,w)->{if(w==0)estimatorSettings();else if(w==1)cloudSettings();else editGoals();})
            .setNegativeButton("Done",null).show();
    }
    private void cloudSettings(){
        pullMeal();
        LinearLayout p=column();p.setPadding(dp(20),dp(8),dp(20),0);
        String savedSite=prefs.getString("sync_site","");
        add(p,label("Optional. Your local log works without an account. Save the connection once. Only History → Sync now exchanges logs, including edits and deletions. Meal estimates are separate.",14,MUTED,false),8);
        EditText site=field(p,"Private website (HTTPS)",savedSite,false,false);
        site.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        EditText token=field(p,"Personal sync access token","",false,false);
        token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        add(p,label("Use the personal token for your private website, not a provider API key.",13,MUTED,false),8);
        if(!savedSite.isEmpty())add(p,button("Open private website",false,()->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(savedSite)));}catch(Exception e){notice("No browser is available.");}
        }),8);
        if(!syncStatus.isEmpty())add(p,label(syncStatus,13,MUTED,false),8);
        ScrollView sc=new ScrollView(this);sc.addView(p);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Private cloud sync").setView(sc)
            .setNegativeButton("Done",null).setNeutralButton("Disconnect",(a,b)->{
                prefs.edit().remove(PhotoConsent.KEY).remove("sync_site").remove("sync_token").apply();
                syncStatus="";show();notice("Cloud sync disabled. Your local entries are kept.");
            }).setPositiveButton("Save connection",null).create();
        dialog.setOnShowListener(w->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{CloudSync.configure(prefs,value(site),value(token));syncStatus="";dialog.dismiss();show();notice("Connection saved. Tap Sync now in History when ready.");}
            catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Couldn't encrypt or save the sync connection.");}
        }));
        dialog.show();
    }
    private int activeCount(JSONArray data){
        int count=0;
        for(int i=0;i<data.length();i++)if(!data.optJSONObject(i).optBoolean("deleted"))count++;
        return count;
    }
    private void localChange(){
        syncStatus="Saved on phone • Sync when ready";
    }
    private void syncNow(){
        final String site=prefs.getString("sync_site",""),token=prefs.getString("sync_token","");
        if(site.isEmpty()||token.isEmpty())return;
        if(syncing)return;
        final JSONArray before=entries;
        syncing=true;syncStatus="Sync pending";
        if(tab==2){pullMeal();show();}
        new Thread(()->{
            try{
                final JSONArray snapshot=CloudSync.run(site,token,before);
                runOnUiThread(()->{
                    syncing=false;
                    if(isFinishing()||isDestroyed())return;
                    boolean stillConfigured=site.equals(prefs.getString("sync_site",""))&&token.equals(prefs.getString("sync_token",""));
                    if(stillConfigured){
                        try{
                            boolean newerLocal=entries!=before;
                            write(SyncRecords.merge(entries,snapshot));
                            syncStatus=newerLocal?"New local changes • Tap Sync now again":"Last sync • "+java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))+" • "+activeCount(snapshot)+" cloud records";}
                        catch(Exception e){syncStatus="Could not save the cloud update. Local entries kept.";}
                        if(tab==2){pullMeal();show();}
                        if(tab==2)notice(syncStatus);
                    }
                });
            }catch(Exception e){runOnUiThread(()->{
                syncing=false;
                if(isFinishing()||isDestroyed())return;
                boolean stillConfigured=site.equals(prefs.getString("sync_site",""))&&token.equals(prefs.getString("sync_token",""));
                if(stillConfigured){
                    syncStatus=e instanceof IllegalStateException?e.getMessage():"Sync failed • Check internet and website settings. Saved on phone.";
                    if(tab==2){pullMeal();show();}
                    if(tab==2)notice(syncStatus);
                }
            });}
        },"workout-cloud-sync").start();
    }
    private void estimatorSettings(){
        pullMeal();
        final String target=EstimateClient.target(prefs);
        final boolean custom=!prefs.getString("estimate_endpoint","").isEmpty();
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Meal photo estimates")
            .setNegativeButton("Close",null)
            .setNeutralButton("Advanced",(d,w)->advancedEstimator());
        if(target.isEmpty()){
            dialog.setMessage("Connect your private website first. Its address and access token will also work for meal estimates.")
                .setPositiveButton("Cloud sync",(d,w)->cloudSettings());
        }else{
            boolean enabled=PhotoConsent.enabled(target,prefs.getString(PhotoConsent.KEY,""));
            String service=custom?"your custom estimator":"your configured Cloudflare service";
            dialog.setMessage("Estimate automatically after taking a meal photo?"+(enabled?" (On)":" (Off)")+
                "\n\nEach new camera shot sends a resized photo to "+service+" at "+java.net.URI.create(target).getAuthority()+
                " for an AI calorie and protein estimate. Gallery photos require a manual tap. Review and edit the result, then tap Save meal. Nothing is saved automatically.")
                .setPositiveButton(enabled?"Turn off":"Turn on",(d,w)->{
                    if(enabled)prefs.edit().remove(PhotoConsent.KEY).apply();
                    else if(target.equals(EstimateClient.target(prefs)))prefs.edit().putString(PhotoConsent.KEY,target).apply();
                    show();
                });
        }
        dialog.show();
    }
    private void advancedEstimator(){
        pullMeal();
        LinearLayout p=column();p.setPadding(dp(21),dp(8),dp(21),0);
        add(p,label("You don't need this for workouts or manual food logs. The estimator uses only a photo you choose to send and the meal details on this screen. Use an HTTPS server you control.",14,MUTED,false),9);
        EditText url=field(p,"Private HTTPS estimate endpoint",prefs.getString("estimate_endpoint",""),false,false);
        url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        EditText token=field(p,"Personal access token","",false,false);
        token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        add(p,label("The token is encrypted on this phone. Never enter a provider API key here.",13,MUTED,false),10);
        add(p,label("Routine: vaibbhubb.in. Exercise photos: Free Exercise DB (public-domain dataset). Hinge illustration: the workout page.",12,MUTED,false),5);
        ScrollView sc=new ScrollView(this);sc.addView(p);
        AlertDialog g=new AlertDialog.Builder(this).setTitle("Advanced • Custom estimator").setView(sc)
            .setNegativeButton("Done",null)
            .setNeutralButton("Disconnect",(a,b)->{
                prefs.edit().remove(PhotoConsent.KEY).remove("estimate_endpoint").remove("estimate_token").apply();show();notice("Override cleared. Cloud sync is used if connected.");
            }).setPositiveButton("Save connection",null).create();
        g.setOnShowListener(z->g.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{EstimateClient.configure(prefs,value(url),value(token));g.dismiss();show();notice("Private estimator settings saved");}
            catch(Exception e){notice(e instanceof IllegalArgumentException?e.getMessage():"Couldn't encrypt or save the connection.");}
        }));
        g.show();
    }
    private void camera(){
        pullMeal();
        photoGeneration++;
        photoConsent.start(EstimateClient.target(prefs),prefs.getString(PhotoConsent.KEY,""));
        File dest=new File(getCacheDir(),CaptureProvider.FILE);dest.delete();
        Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT,CaptureProvider.CAPTURE_URI);
        i.setClipData(ClipData.newRawUri("Workout meal",CaptureProvider.CAPTURE_URI));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(i,CAMERA);}catch(Exception e){photoConsent.finish(true,false);notice("No camera app available. Choose an existing photo instead.");}
    }
    private void picker(){
        photoGeneration++;
        pullMeal();
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");
        try{startActivityForResult(i,PHOTO);}catch(Exception e){notice("No photo picker available.");}
    }
    @Override protected void onActivityResult(int r,int c,Intent data){
        super.onActivityResult(r,c,data);
        if(r!=CAMERA&&r!=PHOTO)return;
        final String approved=photoConsent.finish(r==CAMERA,c==RESULT_OK);
        if(r==CAMERA)revokeUriPermission(CaptureProvider.CAPTURE_URI,Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);
        File raw=new File(getCacheDir(),CaptureProvider.FILE);
        if(c!=RESULT_OK){if(r==CAMERA)raw.delete();return;}
        Uri uri=r==CAMERA?CaptureProvider.CAPTURE_URI:data==null?null:data.getData();
        if(uri==null){if(r==CAMERA)raw.delete();return;}
        final int generation=++photoGeneration;
        new Thread(()->{
            try{
                Bitmap result=downsample(uri);
                if(result==null)throw new IOException("No image");
                ByteArrayOutputStream encoded=new ByteArrayOutputStream();
                for(int quality:new int[]{82,65,45}){
                    encoded.reset();result.compress(Bitmap.CompressFormat.JPEG,quality,encoded);
                    if(encoded.size()<=1024*1024)break;
                }
                byte[] clean=encoded.toByteArray();
                if(clean.length==0||clean.length>1024*1024)throw new IOException("Photo size");
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()||generation!=photoGeneration)return;
                    pullMeal();clearPhoto();bitmap=result;photoJpeg=clean;tab=1;
                    if(PhotoConsent.allowed(approved,EstimateClient.target(prefs),prefs.getString(PhotoConsent.KEY,"")))
                        estimate(approved);
                    else show();
                });
            }catch(Exception e){runOnUiThread(()->notice("Couldn't load that image. Try another photo."));}
            finally{if(r==CAMERA)raw.delete();}
        },"workout-photo").start();
    }
    private Bitmap downsample(Uri uri)throws IOException{
        if(Build.VERSION.SDK_INT>=28){
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                float ratio=Math.min(1f,1024f/Math.max(w,h));
                decoder.setTargetSize(Math.max(1,Math.round(w*ratio)),Math.max(1,Math.round(h*ratio)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<=0||o.outHeight<=0)throw new IOException("Empty image");
        o.inJustDecodeBounds=false;o.inSampleSize=1;
        while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1300)o.inSampleSize*=2;
        Bitmap b;
        try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
        if(b==null)throw new IOException("Unable to decode");
        android.graphics.Matrix transform=new android.graphics.Matrix();
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in!=null){
                int orientation=new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);
                switch(orientation){
                    case 2: transform.setScale(-1,1);break;
                    case 3: transform.setRotate(180);break;
                    case 4: transform.setScale(1,-1);break;
                    case 5: transform.setRotate(90);transform.postScale(-1,1);break;
                    case 6: transform.setRotate(90);break;
                    case 7: transform.setRotate(270);transform.postScale(-1,1);break;
                    case 8: transform.setRotate(270);break;
                }
            }
        }catch(IOException ignored){}
        if(!transform.isIdentity())b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),transform,true);
        float ratio=Math.min(1f,1024f/Math.max(b.getWidth(),b.getHeight()));
        return ratio==1f?b:Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*ratio)),Math.max(1,Math.round(b.getHeight()*ratio)),true);
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);return c;}
    private LinearLayout row(){LinearLayout rr=new LinearLayout(this);rr.setOrientation(LinearLayout.HORIZONTAL);rr.setGravity(Gravity.CENTER_VERTICAL);return rr;}
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setLineSpacing(dp(2),1);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private TextView button(String text,boolean active,Runnable click){
        Button b=new Button(this);b.setAllCaps(false);b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setText(text);b.setTextColor(active?DARK:WHITE);b.setTextSize(14);
        b.setPadding(dp(9),dp(6),dp(9),dp(6));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setBackground(ripple(active?ACID:NAV,12,active?ACID:LINE));
        b.setOnClickListener(v->click.run());return b;
    }
    private android.graphics.drawable.RippleDrawable ripple(int color,int radius,int stroke){
        int[][] states={{android.R.attr.state_pressed},{android.R.attr.state_focused},{}};
        android.content.res.ColorStateList ink=new android.content.res.ColorStateList(states,new int[]{0x36ffffff,0x28cbf77b,0x18ffffff});
        return new android.graphics.drawable.RippleDrawable(ink,background(color,radius,stroke),null);
    }
    private TextView kicker(String title){
        TextView t=label(title,11,ACID,true);t.setLetterSpacing(.14f);return t;
    }
    private GradientDrawable background(int color,int radius,int stroke){
        GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));b.setStroke(dp(1),stroke);return b;
    }
    private void equal(LinearLayout row,View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,WRAP,1);
        p.setMargins(dp(3),0,dp(3),0);row.addView(v,p);
    }
    private void add(LinearLayout parent,View v,int after){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,WRAP);p.bottomMargin=dp(after);parent.addView(v,p);
    }
    private LinearLayout card(LinearLayout parent){
        LinearLayout c=column();c.setPadding(dp(16),dp(15),dp(16),dp(15));
        c.setBackground(background(PANEL,19,LINE));add(parent,c,13);return c;
    }
    private void heading(String eyebrow,String title,String subtitle){
        add(content,kicker(eyebrow),4);
        TextView h=label(title,36,WHITE,true);h.setLetterSpacing(-.028f);
        h.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        if(android.os.Build.VERSION.SDK_INT>=28)h.setAccessibilityHeading(true);add(content,h,4);
        add(content,label(subtitle,15,MUTED,false),19);
    }
    private EditText field(LinearLayout p,String title,String defaultValue,boolean numeric,boolean decimal){
        TextView l=label(title,13,MUTED,true);
        EditText e=new EditText(this);e.setId(View.generateViewId());l.setLabelFor(e.getId());add(p,l,5);
        e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setTextSize(16);e.setSingleLine(true);
        e.setInputType(numeric?InputType.TYPE_CLASS_NUMBER|(decimal?InputType.TYPE_NUMBER_FLAG_DECIMAL:0):InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setPadding(dp(13),dp(9),dp(13),dp(9));e.setMinimumHeight(dp(49));e.setBackground(background(BG,12,LINE));
        e.setOnFocusChangeListener((v,focused)->e.setBackground(background(focused?0xff111a12:BG,12,focused?ACID:LINE)));
        e.setText(defaultValue);add(p,e,12);return e;
    }
    private static String value(EditText e){return e.getText().toString().trim();}
    private void pickDate(LocalDate current,java.util.function.Consumer<LocalDate> result){
        new DatePickerDialog(this,(view,y,m,d)->result.accept(LocalDate.of(y,m+1,d)),current.getYear(),current.getMonthValue()-1,current.getDayOfMonth()).show();
    }
    private void notice(String s){Toast.makeText(this,s==null?"Could not complete that action.":s,Toast.LENGTH_SHORT).show();}
    private static LocalDate dateOf(String s,LocalDate fallback){try{return LocalDate.parse(s);}catch(Exception e){return fallback;}}
    private static String limit(String s,int n){return s.length()>n?s.substring(0,n):s;}
    private static int whole(String s,int min,int max){return InputValues.whole(s,min,max);}
    private static String number(String s,int min,int max){return InputValues.number(s,min,max);}
    private static byte[] readBounded(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;
        while((n=in.read(buffer))!=-1){if(out.size()+n>max)throw new IOException("Asset too large");out.write(buffer,0,n);}return out.toByteArray();
    }
}

