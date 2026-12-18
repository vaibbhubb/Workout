package in.vaibbhubb.workout;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Read-only reference. Never reads or writes the workout journal. */
public final class MuscleBrowserActivity extends Activity {
    private static final int BG=0xff000000, PANEL=0xff101010, LINE=0xff323232,
        INK=0xfff5f8f4, MUTED=0xffb2bdb4, ACCENT=0xffffdb36, TINT=0xff191708;
    private static final int MATCH=ViewGroup.LayoutParams.MATCH_PARENT, WRAP=ViewGroup.LayoutParams.WRAP_CONTENT;
    private JSONArray groups=new JSONArray();
    private String selected="", subgroup="", backlink="";
    private int catalogScroll;
    private ScrollView scroll;
    private LinearLayout body;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        try(InputStream in=getAssets().open("muscle_catalog.json")){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buffer=new byte[4096];
            for(int n;(n=in.read(buffer))!=-1;)data.write(buffer,0,n);
            groups=new JSONObject(new String(data.toByteArray(),StandardCharsets.UTF_8)).getJSONArray("groups");
        }catch(Exception ignored){}
        if(state!=null){selected=state.getString("group","");subgroup=state.getString("subgroup","");backlink=state.getString("backlink","");catalogScroll=state.getInt("catalogScroll");}
        if(!"cardio".equals(selected)&&findGroup(selected)==null)if(!backlink.isEmpty()){selected=backlink;backlink="";}else{selected="";}
        subgroup="";
        showScreen();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        if(selected.isEmpty()&&scroll!=null)catalogScroll=scroll.getScrollY();
        state.putString("group",selected);state.putString("subgroup",subgroup);state.putString("backlink",backlink);state.putInt("catalogScroll",catalogScroll);
        super.onSaveInstanceState(state);
    }
    @Override public void onBackPressed(){
        if(selected.isEmpty()){finish();return;}
        if(!backlink.isEmpty()){selected=backlink;backlink="";}else{selected="";}
        subgroup="";
        showScreen();
    }
    private JSONObject findGroup(String id){
        for(int i=0;i<groups.length();i++){
            JSONObject g=groups.optJSONObject(i);
            if(g!=null&&g.optString("id").equals(id))return g;
        }
        return null;
    }
    private void showScreen(){
        JSONObject group=findGroup(selected);
        LinearLayout root=stack();root.setBackgroundColor(BG);
        LinearLayout toolbar=new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(16),dp(7),dp(16),dp(7));
        Button back=button(selected.isEmpty()?"Back":findGroup(backlink)==null?"All muscle groups":"Back to "+findGroup(backlink).optString("name"));
        back.setOnClickListener(v->onBackPressed());
        toolbar.addView(back,new LinearLayout.LayoutParams(WRAP,WRAP));
        append(root,toolbar,0);
        scroll=new ScrollView(this);scroll.setFillViewport(true);
        body=stack();body.setPadding(dp(20),dp(10),dp(20),dp(30));
        scroll.addView(body,new ScrollView.LayoutParams(MATCH,WRAP));
        root.addView(scroll,new LinearLayout.LayoutParams(MATCH,0,1));
        if("cardio".equals(selected))showCardio();else if(group==null)showCatalog();else showExercises(group);
        LinearLayout nav=new LinearLayout(this);nav.setPadding(dp(7),dp(4),dp(7),dp(7));
        for(int i:new int[]{1,0,3}){
            Button tab=button(i==1?"Food":i==0?"Workout":"Browse by muscles");
            tab.setSelected(i==3);tab.setTextColor(i==3?ACCENT:MUTED);
            if(i!=3)tab.setOnClickListener(v->{setResult(RESULT_OK,new android.content.Intent().putExtra("openTab",i));finish();});
            else tab.setOnClickListener(v->{if(!selected.isEmpty())onBackPressed();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(60),1);lp.leftMargin=dp(3);lp.rightMargin=dp(3);nav.addView(tab,lp);
        }
        append(root,nav,0);
        setContentView(root);
        if(selected.isEmpty()&&catalogScroll>0)scroll.post(()->scroll.scrollTo(0,catalogScroll));
    }
    private void showCatalog(){
        title("TRAINING REFERENCE","Browse by muscles","Choose a highlighted muscle group for exercises and offline form images.");
        LinearLayout centered=new LinearLayout(this);centered.setGravity(Gravity.CENTER);
        centered.addView(tile("cardio","Cardio","Browse cardio exercises",true),new LinearLayout.LayoutParams(dp(178),WRAP));append(body,centered,11);
        if(groups.length()==0){append(body,text("The reference could not be loaded.",15,MUTED,false),16);return;}
        for(int i=0;i<groups.length();i+=2){
            LinearLayout row=new LinearLayout(this);
            for(int k=i;k<i+2;k++){
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,WRAP,1);
                if(k>i)lp.leftMargin=dp(9);
                JSONObject group=groups.optJSONObject(k);
                if(group==null){row.addView(new View(this),lp);continue;}
                String id=group.optString("id");
                row.addView(tile(id,group.optString("name"),group.optString("description"),false),lp);
            }
            append(body,row,9);
        }
        append(body,text("Form photos: Free Exercise DB (Unlicense). Original Workout illustrations are labeled.",12,MUTED,false),18);
    }
    private LinearLayout tile(String id,String name,String desc,boolean cardio){
        LinearLayout tile=stack();tile.setPadding(dp(7),dp(8),dp(7),dp(9));
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffdb36),pill(0xff101010),null));
        tile.setContentDescription(name+". "+desc+". Open exercises.");
        tile.setFocusable(true);
        tile.setOnClickListener(v->{catalogScroll=scroll.getScrollY();selected=id;subgroup="";backlink="";showScreen();});
        ImageView art=new ImageView(this);art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        for(String extension:new String[]{".webp",".png"}){
            try(InputStream in=getAssets().open("muscle-anatomy/"+id+extension)){
                Bitmap image=BitmapFactory.decodeStream(in);
                if(image!=null){art.setImageBitmap(image);break;}
            }catch(Exception ignored){}
        }
        if(art.getDrawable()==null&&!cardio)art.setImageDrawable(new BodyMap(id));
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(art,new LinearLayout.LayoutParams(MATCH,dp(cardio?90:100)));
        TextView label=text(name,16,cardio?ACCENT:INK,true);label.setGravity(Gravity.CENTER);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        append(tile,label,3);return tile;
    }
    private void showCardio(){
        title("TRAINING REFERENCE","Cardio","Reference only. Browsing does not change your daily cardio or log.");
        String[][] moves={
            {"Incline treadmill walk","Start at an easy pace. Keep your posture tall and lower the incline if you need to hold the rails."},
            {"Stationary bike","Set the saddle so your knee remains slightly bent at the bottom of each pedal stroke."},
            {"Rowing machine","Drive with legs, then torso, then arms. Reverse the sequence as you return."},
            {"Elliptical","Stand upright, keep both feet planted, and use an easy resistance until the motion feels smooth."},
            {"Stair climber","Use steady steps and avoid leaning heavily on the rails."},
            {"Brisk walk","Choose a pace you can maintain and a route suited to you."}};
        for(String[] move:moves){
            LinearLayout item=stack();item.setPadding(dp(13),dp(12),dp(13),dp(12));item.setBackground(pill(PANEL));
            append(item,text(move[0],19,INK,true),0);append(item,text(move[1],14,MUTED,false),5);
            append(body,item,10);
        }
    }
    private void showExercises(JSONObject group){
        String name=group.optString("name");
        title("MUSCLE GROUP",name,group.optString("description"));
        JSONArray exercises=group.optJSONArray("exercises");
        if(exercises==null)return;
        JSONArray sections=group.optJSONArray("subgroups");
        if(sections!=null&&sections.length()>0){
            addSectionFilter("","All areas");
            for(int n=0;n<sections.length();n++){
                JSONObject area=sections.optJSONObject(n);
                if(area!=null)addSectionFilter(area.optString("id"),area.optString("name"));
            }
        }
        JSONArray links=group.optJSONArray("crossLinks");
        if(links!=null)for(int n=0;n<links.length();n++){
            JSONObject item=links.optJSONObject(n);
            if(item==null||findGroup(item.optString("group"))==null)continue;
            Button link=button("Explore "+item.optString("label")+" ›");
            link.setOnClickListener(v->{
                backlink=selected;
                selected=item.optString("group");
                subgroup=item.optString("subgroup");
                showScreen();
            });
            append(body,link,6);
        }
        for(int i=0;i<exercises.length();i++){
            JSONObject ex=exercises.optJSONObject(i);if(ex==null||(!subgroup.isEmpty()&&!subgroup.equals(ex.optString("subgroup"))))continue;
            LinearLayout card=stack();
            card.setPadding(dp(12),dp(12),dp(12),dp(12));
            card.setBackground(pill(PANEL));
            String exerciseName=ex.optString("name");
            TextView heading=text(exerciseName,19,INK,true);
            heading.setAccessibilityHeading(true);
            append(card,heading,0);
            append(card,text(ex.optString("equipment"),13,ACCENT,true),3);
            append(card,text(ex.optString("cue"),14,MUTED,false),6);
            boolean drawing="workout-original".equals(ex.optString("source"));
            if(drawing)append(card,text("Workout form illustration",12,MUTED,true),5);
            JSONArray photos=ex.optJSONArray("images");
            if(photos!=null){
                boolean hold=ex.optBoolean("hold");
                LinearLayout positions=new LinearLayout(this);
                for(int n=0;n<(hold?1:photos.length());n++){
                    String stage=hold?"Hold position":n==0?"Position 1":"Position 2";
                    LinearLayout column=stack();
                    ImageView photo=new ImageView(this);
                    photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    photo.setBackground(pill(0xffeff1ef));photo.setClipToOutline(true);
                    String label=exerciseName+": "+stage+(drawing?" form illustration":" form photo");
                    photo.setContentDescription(label);
                    try(InputStream in=getAssets().open(photos.optString(hold?1:n))){
                        Bitmap bitmap=BitmapFactory.decodeStream(in);
                        if(bitmap!=null){
                            photo.setImageBitmap(bitmap);
                            photo.setContentDescription(label+". Tap to enlarge.");
                            photo.setFocusable(true);photo.setOnClickListener(v->enlarge(label,bitmap));
                        }
                        else photo.setContentDescription(exerciseName+": form photo unavailable");
                    }catch(Exception ignored){photo.setContentDescription(exerciseName+": form photo unavailable");}
                    column.addView(photo,new LinearLayout.LayoutParams(MATCH,dp(hold?180:122)));
                    append(column,text(stage,12,MUTED,true),4);
                    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,WRAP,1);
                    if(n>0)cp.leftMargin=dp(6);
                    positions.addView(column,cp);
                }
                append(card,positions,10);
            }
            append(body,card,13);
        }
        append(body,text("Form photos: Free Exercise DB (Unlicense). Original Workout illustrations are labeled.",12,MUTED,false),18);
    }
    private void addSectionFilter(String area,String caption){
        Button filter=button(caption);
        boolean active=area.equals(subgroup);
        filter.setSelected(active);
        if(active)filter.setTextColor(ACCENT);
        filter.setOnClickListener(v->{subgroup=area;showScreen();});
        append(body,filter,6);
    }
    private void enlarge(String label,Bitmap bitmap){
        ImageView enlarged=new ImageView(this);
        enlarged.setImageBitmap(bitmap);enlarged.setContentDescription(label);
        enlarged.setAdjustViewBounds(true);enlarged.setMaxHeight(dp(420));
        enlarged.setScaleType(ImageView.ScaleType.FIT_CENTER);
        new AlertDialog.Builder(this).setTitle(label).setView(enlarged)
            .setPositiveButton("Close",null).show();
    }
    private void title(String context,String title,String subtitle){
        TextView eyebrow=text(context,11,ACCENT,true);
        eyebrow.setLetterSpacing(.14f);
        append(body,eyebrow,0);
        TextView h=text(title,29,INK,true);
        h.setAccessibilityHeading(true);append(body,h,5);
        append(body,text(subtitle,15,MUTED,false),4);
    }
    private LinearLayout stack(){
        LinearLayout view=new LinearLayout(this);view.setOrientation(LinearLayout.VERTICAL);return view;
    }
    private void append(LinearLayout host,View view,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,WRAP);
        p.topMargin=dp(top);host.addView(view,p);
    }
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private Button button(String value){
        Button b=new Button(this);b.setText(value);b.setTextColor(INK);b.setAllCaps(false);
        b.setTextSize(14);b.setLetterSpacing(0);b.setPadding(dp(10),dp(8),dp(10),dp(8));
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffdb36),pill(TINT),null));
        return b;
    }
    private GradientDrawable pill(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(15));d.setStroke(dp(1),LINE);return d;
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}

    /** Original schematic of anterior/posterior body regions, not anatomical detail. */
    private static final class BodyMap extends Drawable{
        private final String id;
        private final boolean posterior;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        BodyMap(String id){
            this.id=id;
            posterior="back,triceps,glutes,hamstrings,calves".contains(id);
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();if(b.isEmpty())return;
            c.save();c.translate(b.left,b.top);c.scale(b.width()/76f,b.height()/102f);
            paint.setColor(0xff729078);
            c.drawOval(32,2,44,16,paint);
            c.drawRoundRect(34,14,42,25,2,2,paint);
            Path torso=new Path();
            torso.moveTo(25,22);torso.quadTo(38,17,51,22);torso.lineTo(49,40);
            torso.quadTo(47,48,50,58);torso.quadTo(38,62,26,58);
            torso.quadTo(29,49,27,40);torso.close();
            c.drawPath(torso,paint);
            for(int i=0;i<2;i++){
                c.save();
                if(i==1){c.translate(76,0);c.scale(-1,1);}
                paint.setColor(0xff729078);
                c.drawRoundRect(20,22,29,43,5,5,paint);
                c.drawRoundRect(17,39,25,62,4,4,paint);
                c.drawOval(16,57,24,67,paint);
                c.drawRoundRect(26,55,37,79,5,5,paint);
                c.drawRoundRect(27,76,36,99,4,4,paint);
                c.drawOval(25,95,36,101,paint);
                paint.setColor(ACCENT);
                switch(id){
                    case "chest":c.drawRoundRect(28,25,37,35,4,4,paint);break;
                    case "back":{
                        Path lat=new Path();lat.moveTo(26,25);lat.lineTo(37,24);lat.lineTo(37,48);
                        lat.quadTo(29,43,26,25);lat.close();c.drawPath(lat,paint);break;
                    }
                    case "shoulders":c.drawOval(20,22,30,32,paint);break;
                    case "biceps":case "triceps":c.drawRoundRect(21,30,27,42,3,3,paint);break;
                    case "forearms":c.drawRoundRect(18,43,24,57,3,3,paint);break;
                    case "core":c.drawRoundRect(31,36,37,51,2,2,paint);break;
                    case "glutes":c.drawOval(27,51,38,61,paint);break;
                    case "quads":case "hamstrings":c.drawRoundRect(28,58,36,75,4,4,paint);break;
                    case "calves":c.drawOval(28,77,36,91,paint);break;
                    default:break;
                }
                c.restore();
            }
            if(posterior){
                paint.setColor(0xff34483a);paint.setStrokeWidth(.8f);
                c.drawLine(38,23,38,49,paint);
            }
            c.restore();
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
