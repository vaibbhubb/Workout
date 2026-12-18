package in.vaibbhubb.workout;
import org.json.*;
import java.time.*;
import java.nio.file.*;

public final class SyncChecks {
    private static final String OLDER="2026-11-03T10:21:00.000Z",NEWER="2026-12-15T13:57:00.000Z";
    static JSONObject item(String id,String type,String stamp)throws Exception {
        return new JSONObject().put("id",id).put("type",type).put("updatedAt",stamp).put("date","2026-12-15");
    }
    static void same(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
    static void assert_(boolean c){if(!c)throw new AssertionError("Assertion failed");}
    public static void main(String[] args)throws Exception{
        JSONObject food=item("food_fixture","meal",OLDER).put("title","Paneer momos").put("portion","6 pieces").put("calories","400").put("protein","0").put("note","Estimated");
        JSONObject workout=item("workout_fixture","exercise",OLDER).put("title","Bench press").put("sets",4).put("reps",8).put("weight","").put("note","");
        JSONObject sleep=item("sleep_2026-12-15","sleep",OLDER).put("hours","7.5");
        JSONArray inputs=new JSONArray().put(food).put(workout).put(sleep);
        JSONArray encoded=SyncRecords.encode(inputs), round=SyncRecords.decode(encoded);
        same(encoded.getJSONObject(0).getJSONObject("data").getDouble("calories_kcal"),400.0);
        same(encoded.getJSONObject(0).getJSONObject("data").getDouble("protein_g"),0.0);
        assert_(!encoded.getJSONObject(1).getJSONObject("data").has("weightKg"));
        same(round.getJSONObject(0).getString("protein"),"0");
        same(round.getJSONObject(2).getString("hours"),"7.5");
        same(round.getJSONObject(1).getInt("reps"),8);
        same(SyncRecords.pending(encoded,encoded).length(),0);
        JSONObject edited=new JSONObject(food.toString()).put("title","Paneer and cabbage momos").put("updatedAt",NEWER);
        JSONArray remote=SyncRecords.encode(new JSONArray().put(edited));
        same(SyncRecords.pending(encoded,remote).length(),2);
        same(SyncRecords.merge(inputs,SyncRecords.decode(remote)).getJSONObject(0).getString("title"),edited.getString("title"));
        JSONObject deletion=item("workout_fixture","exercise",NEWER).put("deleted",true);
        JSONArray del=SyncRecords.decode(SyncRecords.encode(new JSONArray().put(deletion)));
        assert_(del.getJSONObject(0).getBoolean("deleted"));
        assert_(SyncRecords.merge(inputs,del).getJSONObject(1).getBoolean("deleted"));
        same(SyncRecords.pending(SyncRecords.encode(SyncRecords.merge(inputs,del)),encoded).length(),1);
        JSONObject revive=new JSONObject(workout.toString()).put("updatedAt",SyncRecords.nowAfter(NEWER));
        assert_(!SyncRecords.merge(del,new JSONArray().put(revive)).getJSONObject(0).optBoolean("deleted"));
        ProgressMetrics m=new ProgressMetrics(LocalDate.parse("2026-12-16"),56);
        assert_(m.includes(LocalDate.parse("2026-10-22")));
        assert_(!m.includes(LocalDate.parse("2026-10-21")));
        LocalDate date=LocalDate.parse("2026-12-15");
        m.meal(date,420.0,22.0);m.meal(date,null,null);m.meal(date,0.0,null);
        same(m.mealCount,3);same(m.mealsWithCalories,2);same(m.calorieDays.size(),1);
        same(m.kcal,420.0);same(m.protein,22.0);
        m.workout(date,"Squat",3,6,40.0);m.workout(date,"Squat",1,2,60.0);
        same(m.trainingDays.size(),1);same(m.sets,4);same(m.bestWeight.get("Squat"),60.0);same(m.weightVolume,840.0);
        m.sleep(date,7.5);same(m.sleepHours,7.5);
        Path app=Path.of("android/app/assets");
        if(!Files.exists(app))app=Path.of("app/assets");
        TrainingCards.Catalog cards=new TrainingCards.Catalog(
            new JSONObject(Files.readString(app.resolve("routine.json"))),
            new JSONObject(Files.readString(app.resolve("muscle_catalog.json"))));
        for(int day=0;day<6;day++){
            same(cards.days.get(day).size(),4);
            for(String initial:cards.days.get(day)){
                java.util.List<TrainingCards.Exercise> options=cards.choices(initial);
                assert_(options.size()>1);
                for(TrainingCards.Exercise pick:options){
                    assert_(Files.isRegularFile(app.resolve(pick.first)));
                    assert_(Files.isRegularFile(app.resolve(pick.second)));
                    same(pick.group,cards.all.get(initial).group);
                }
            }
        }
        same(cards.days.get(6).size(),0);
        same(cards.days.get(0),java.util.Arrays.asList("Wide-Grip Lat Pulldown","Seated Cable Row","Rope Face Pulls","Standing Dumbbell Curl"));
        same(cards.days.get(1).get(0),"Flat Barbell Bench Press");
        same(TrainingCards.heading(0,new JSONObject().put("dayTitle","Tuesday — Pull A")),"Pull day");
        same(TrainingCards.heading(1,new JSONObject().put("dayTitle","Monday — Push A")),"Push day");
        same(TrainingCards.focus(0,new JSONObject().put("focus","Back Width & Biceps + Cycling Intervals")),"Back Width & Biceps");
        same(TrainingCards.focus(1,new JSONObject().put("focus","Heavy Chest & Triceps + Abs & Incline Walk")),"Heavy Chest & Triceps");
        TrainingCards draft=new TrainingCards(date,cards.days.get(1),null,cards);
        TrainingCards.Card first=draft.cards.get(0),second=draft.cards.get(1);
        first.sets=3;first.reps="37";first.kg="20";
        second.sets=2;second.reps="18";
        assert_(!draft.replace(0,cards.all.get("Dumbbell lateral raise"),cards));
        assert_(!draft.replace(0,cards.all.get(second.name),cards));
        JSONObject aggregate=draft.records().getJSONObject(0);
        same(aggregate.getInt("totalReps"),37);assert_(!aggregate.has("reps"));
        JSONObject fromCloud=SyncRecords.decode(SyncRecords.encode(new JSONArray().put(aggregate))).getJSONObject(0);
        same(fromCloud.getInt("totalReps"),37);assert_(!fromCloud.has("reps"));
        same(TrainingCards.totalReps(fromCloud),37);same(TrainingCards.totalReps(workout),32);
        ProgressMetrics combined=new ProgressMetrics(date,1);
        combined.workoutTotal(date,"Bench",3,37,20.0);
        same(combined.weightVolume,740.0);
        TrainingCards restoredCards=new TrainingCards(date,cards.days.get(1),draft.encode(),cards);
        same(restoredCards.cards.get(0).reps,"37");
        assert_(draft.replace(0,cards.all.get("Push-up"),cards));
        same(draft.cards.get(0).sets,0);same(draft.cards.get(0).reps,"");same(draft.cards.get(0).kg,"");
        same(draft.cards.get(1).reps,"18");same(draft.records().length(),1);
        same(draft.records().getJSONObject(0).getString("title"),second.name);
        JSONObject cardio=item("cardio_fixture","exercise",NEWER).put("title","No cardio")
            .put("activityType","cardio").put("cardioMinutes",0).put("intensity","easy");
        JSONArray cardioEncoded=SyncRecords.encode(new JSONArray().put(cardio));
        JSONObject cardioData=cardioEncoded.getJSONObject(0).getJSONObject("data");
        same(cardioData.getString("activityType"),"cardio");same(cardioData.getInt("cardioMinutes"),0);
        assert_(!cardioData.has("sets"));same(SyncRecords.decode(cardioEncoded).getJSONObject(0).getString("intensity"),"easy");
        DailyTrends trends=new DailyTrends();
        LocalDate mon=LocalDate.parse("2026-12-14"),tue=mon.plusDays(1),sun=mon.minusDays(1);
        trends.sum(DailyTrends.Metric.SETS,mon,18);trends.sum(DailyTrends.Metric.CARDIO,mon,25);
        DailyTrends.Goals goals=new DailyTrends.Goals(8,25,8,1900,64);
        assert_(trends.score(goals,mon).points==null);same(trends.score(goals,mon).reported,2);
        trends.put(DailyTrends.Metric.SLEEP,mon,8);
        same(trends.score(goals,mon).points,100);
        assert_(trends.score(goals,sun).rest);assert_(trends.score(goals,sun).points==null);
        trends.put(DailyTrends.Metric.CARDIO,tue,0);
        same(trends.delta(DailyTrends.Metric.CARDIO,tue),-25.0);
        assert_(trends.delta(DailyTrends.Metric.CARDIO,tue.plusDays(1))==null);
        assert_(trends.delta(DailyTrends.Metric.CARDIO,mon)==null);
        same(trends.score(new DailyTrends.Goals(0,25,0,0,0),tue).points,0);
        SessionPlan session=SessionPlan.blank(mon);
        same(session.celebration(),"");
        SessionPlan.Slot bench=session.add("Flat Barbell Bench Press");
        bench.setPlanned(3);bench.reps="8";bench.weight="32.5";
        SessionPlan.Slot fly=session.add("Pec-Deck Chest Fly");
        fly.reps="12";
        bench.toggle(0,true);bench.toggle(2,true);
        same(session.checked(),2);same(session.planned(),5);assert_(!session.complete());
        bench.counts[0]="10";bench.counts[2]="12";bench.loads[2]="35";SessionPlan restored=SessionPlan.restore(session.encode(),mon);
        same(restored.checked(),2);same(restored.planned(),5);same(restored.slots.get(0).weight,"32.5");
        JSONArray partial=restored.ledgerEntries();
        same(partial.length(),2);same(partial.getJSONObject(0).getInt("sets"),1);
        JSONArray varied=SyncRecords.decode(SyncRecords.encode(partial));
        same(varied.getJSONObject(0).getInt("reps"),10);same(varied.getJSONObject(1).getInt("reps"),12);
        same(varied.getJSONObject(1).getString("weight"),"35");
        same(SyncRecords.encode(partial).getJSONObject(0).getJSONObject("data").getInt("sets"),1);
        same(SessionPlan.appendOnce(SessionPlan.appendOnce(new JSONArray(),partial),partial).length(),2);
        bench.toggle(1,true);fly.toggle(0,true);
        same(session.celebration(),"");
        fly.toggle(1,true);same(session.celebration(),"Yayy, proud of you Vaibhav!");
        bench.setPlanned(2);same(bench.checked,3);same(session.checked(),4);assert_(session.complete());
        fly.toggle(0,false);assert_(!session.complete());same(session.celebration(),"");
        bench.counts[0]="";
        boolean missing=false;
        try{session.ledgerEntries();}catch(IllegalArgumentException logged){missing=true;}
        assert_(missing);
        same(SessionCatalog.forDay(2).length,4);
        same(SessionCatalog.forDay(2)[1].title,"Legs · hamstrings");
        assert_(java.util.Arrays.asList(SessionCatalog.forDay(0)[0].exercises).contains("Machine Chest Press"));
        assert_(!java.util.Arrays.asList(SessionCatalog.forDay(0)[0].exercises).contains("Wide-Grip Lat Pulldown"));
        for(int day=0;day<6;day++){
            java.util.List<String> opts=DailyExerciseChoices.forDay(day);
            same(opts.size(),12);
            same(new java.util.HashSet<>(opts).size(),12);
        }
        same(DailyExerciseChoices.forDay(6).size(),0);
        same(DailyExerciseChoices.dateInSameWeek(mon.plusDays(4),0),mon);
        same(DailyExerciseChoices.dateInSameWeek(mon.plusDays(6),3),mon.plusDays(3));
        java.util.List<String> push=DailyExerciseChoices.forDay(3);
        assert_(push.contains("Incline Barbell Bench Press"));
        assert_(!push.contains("Wide-Grip Lat Pulldown"));
        java.util.List<String> legs=DailyExerciseChoices.forDay(2);
        assert_(legs.contains("Seated Leg Curl")&&legs.contains("Barbell Hip Thrust")&&legs.contains("Seated Calf Raise"));
        SessionPlan customChoices=SessionPlan.blank(mon.plusDays(3));
        for(String name:push)customChoices.add(name);
        same(customChoices.slots.size(),12);
        customChoices.slots.get(1).reps="10";
        customChoices.slots.get(1).toggle(0,true);
        SessionPlan reopened=SessionPlan.restore(customChoices.encode(),mon.plusDays(3));
        same(reopened.slots.size(),12);
        same(reopened.ledgerEntries().length(),1);
        same(reopened.ledgerEntries().getJSONObject(0).getInt("sets"),1);
        same(reopened.ledgerEntries().getJSONObject(0).getString("title"),push.get(1));
        if(args.length>0&&"fixture".equals(args[0]))
            System.out.println(new JSONObject().put("records",encoded));
        else if(args.length>1&&"verify-web".equals(args[0])){
            JSONObject reply=new JSONObject(new String(Files.readAllBytes(Paths.get(args[1])),java.nio.charset.StandardCharsets.UTF_8));
            JSONArray decoded=SyncRecords.decode(reply.getJSONArray("records"));
            same(decoded.length(),3);
            assert_(decoded.getJSONObject(0).has("id"));
            for(int i=0;i<decoded.length();i++) assert_(decoded.getJSONObject(i).has("date"));
            System.out.println("Web fixture decoded in Android Java schema");
        }else System.out.println("Sync and progress round-trip checks passed");
    }
}
