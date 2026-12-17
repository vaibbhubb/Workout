package in.vaibbhubb.workout;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.DashPathEffect;
import android.view.MotionEvent;
import android.view.View;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.function.Consumer;

final class DailyGraph extends View {
    private static final int FORE=0xffcbf77b,GRID=0xff343c37,MUTED=0xffb2bdb4,TRACK=0xff203621,GOAL=0xff90cfe9;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Map<LocalDate,Double> series;
    private final LocalDate start,chosen;
    private final int days;
    private final Double goal;
    private final Consumer<LocalDate> tap;
    private static final DateTimeFormatter SHORT=DateTimeFormatter.ofPattern("d MMM");
    DailyGraph(Context ctx,String title,Map<LocalDate,Double> values,LocalDate start,int days,
               LocalDate selected,Double target,Consumer<LocalDate> onDate){
        super(ctx);this.series=values;this.start=start;this.days=days;this.chosen=selected;this.goal=target;this.tap=onDate;
        int logged=0;
        for(int i=0;i<days;i++)if(values.containsKey(start.plusDays(i)))logged++;
        setContentDescription(title+". "+logged+" of "+days+" days logged. Blank days are unlogged. Use the date selector to inspect individual days.");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setClickable(true);
    }
    private float dp(float v){return v*getResources().getDisplayMetrics().density;}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float l=dp(6),r=getWidth()-dp(6),t=dp(15),baseline=getHeight()-dp(23);
        if(r<=l||baseline<=t)return;
        float step=(r-l)/days;
        double max=goal==null?1:goal;
        for(int i=0;i<days;i++){
            Double x=series.get(start.plusDays(i));if(x!=null)max=Math.max(max,x);
        }
        max=Math.max(max,1)*1.07;
        p.setStrokeWidth(dp(1));p.setColor(GRID);
        for(int i=0;i<=4;i++){float y=t+(baseline-t)*i/4;c.drawLine(l,y,r,y,p);}
        for(int i=0;i<days;i++){
            LocalDate date=start.plusDays(i);
            if(!date.equals(chosen))continue;
            float x=l+i*step;
            p.setColor(TRACK);
            c.drawRoundRect(x,t-dp(3),x+step,baseline+dp(4),dp(4),dp(4),p);
        }
        if(goal!=null){
            float gy=baseline-(baseline-t)*(float)(goal/max);
            p.setColor(GOAL);p.setPathEffect(new DashPathEffect(new float[]{dp(5),dp(4)},0));
            c.drawLine(l,gy,r,gy,p);p.setPathEffect(null);
        }
        for(int i=0;i<days;i++){
            LocalDate date=start.plusDays(i); Double count=series.get(date);
            if(count==null)continue;
            float x=l+(i+.5f)*step;
            p.setColor(date.equals(chosen)?0xffefffda:FORE);
            if(count==0){c.drawCircle(x,baseline-dp(2),Math.min(dp(2),step*.38f),p);}
            else{
                float width=Math.max(dp(1),Math.min(dp(24),step*.57f));
                float top=Math.min(baseline-dp(2),baseline-(baseline-t)*(float)(count/max));
                c.drawRoundRect(x-width/2,top,x+width/2,baseline,Math.min(width/2,dp(3)),dp(3),p);
            }
        }
        p.setColor(MUTED);p.setTextSize(dp(11));p.setTextAlign(Paint.Align.LEFT);
        c.drawText(start.format(SHORT),l,getHeight()-dp(5),p);
        p.setTextAlign(Paint.Align.RIGHT);c.drawText(start.plusDays(days-1).format(SHORT),r,getHeight()-dp(5),p);
        if(days>=7&&r-l>dp(200)){
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(start.plusDays(days/2).format(SHORT),(l+r)/2,getHeight()-dp(5),p);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN)return true;
        if(event.getActionMasked()==MotionEvent.ACTION_UP){
            int ix=(int)((event.getX()-dp(6))/Math.max(1,(getWidth()-dp(12))/days));
            ix=Math.max(0,Math.min(days-1,ix));
            performClick();tap.accept(start.plusDays(ix));return true;
        }
        return super.onTouchEvent(event);
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
