package in.vaibbhubb.workout;
import android.content.SharedPreferences;
import java.time.LocalDate;
import org.json.JSONArray;
import org.json.JSONObject;

public final class FixtureActivity extends MainActivity {
    @Override protected void onInitialScreen(){
        SharedPreferences p=getSharedPreferences("workout-local",MODE_PRIVATE);
        LocalDate today=LocalDate.now();
        JSONArray all=new JSONArray();
        try{
            double[] hours={7.5,8.2,-1,6.25,7.4,-1,7.1};
            int[] sets={8,10,0,9,6,0,7}, cardio={26,30,-1,22,0,-1,15};
            int[] calories={1880,2020,-1,2190,1790,-1,1950};
            for(int i=0;i<7;i++){
                String date=today.minusDays(i).toString();
                if(hours[i]>=0)all.put(e("sleep_"+date,"sleep","Sleep",date).put("hours",hours[i]));
                if(sets[i]>0)all.put(e("sample_strength_"+i,"exercise","Strength session",date).put("sets",sets[i]).put("reps",8).put("weight","32.5").put("note","Synthetic screenshot entry"));
                if(cardio[i]>=0)all.put(e("sample_cardio_"+i,"exercise",cardio[i]==0?"No cardio":"Cycling",date)
                    .put("activityType","cardio").put("cardioMinutes",cardio[i]).put("intensity","moderate"));
                if(calories[i]>=0)all.put(e("sample_food_"+i,"meal","Sample daily meal log",date)
                    .put("calories",Integer.toString(calories[i])).put("protein","100").put("note","Synthetic screenshot entry"));
            }
        }catch(Exception e){throw new IllegalStateException(e);}
        int todayBit=1<<(today.getDayOfWeek().getValue()-1);
        int alternate=1<<((today.getDayOfWeek().getValue()+2)%7);
        p.edit().clear().putString("entries",all.toString()).putInt("goal_sets",10).putInt("goal_cardio",30)
         .putFloat("goal_sleep",8f).putInt("goal_calories",2050).putInt("goal_rest",alternate&~todayBit).commit();
        String screen=getIntent().getStringExtra("screen");
        if("session".equals(screen)||"session-complete".equals(screen)){
            try{
                SessionPlan plan=SessionPlan.blank(today);
                String[] chosen={"Flat Barbell Bench Press","Incline Dumbbell Press (30° Bench)","Pec-Deck Chest Fly"};
                for(int i=0;i<chosen.length;i++){
                    SessionPlan.Slot slot=plan.add(chosen[i]);
                    slot.setPlanned(i==2?2:3);
                    slot.reps=i==2?"12":"8";
                    slot.weight=i==0?"35":i==1?"12.5":"";
                    for(int j=0;j<slot.planned;j++)
                        slot.toggle(j,"session-complete".equals(screen)||i!=2);
                }
                p.edit().putString("session_plans",new JSONObject().put(today.toString(),plan.encode()).toString()).commit();
                openPreviewSession();
            }catch(Exception e){throw new IllegalStateException(e);}
        }else openPreviewHistory(!"daily".equals(screen));
    }
    private static JSONObject e(String id,String type,String title,String date)throws Exception{
        return new JSONObject().put("id",id).put("type",type).put("title",title).put("date",date);
    }
}
