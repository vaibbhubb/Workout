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
            new JSONObject(Files.readString(app.resolve("training_program.json"))),
            new JSONObject(Files.readString(app.resolve("muscle_catalog.json"))));
        String[][] ids={
            {"Barbell_Bench_Press_-_Medium_Grip","Incline_Dumbbell_Press","Dumbbell_Shoulder_Press","Cable_Crossover","Side_Lateral_Raise","Triceps_Pushdown_-_Rope_Attachment","Cable_Crunch"},
            {"Pullups","Bent_Over_Barbell_Row","Wide-Grip_Lat_Pulldown","Face_Pull","Dumbbell_Bicep_Curl","Hanging_Knee_Raise"},
            {"Barbell_Squat","Romanian_Deadlift","Leg_Press","Lying_Leg_Curls","Standing_Calf_Raises","Plank"},
            {"Standing_Military_Press","Barbell_Incline_Bench_Press_-_Medium_Grip","Dips_-_Chest_Version","Side_Lateral_Raise","Low_Cable_Crossover","Seated_Triceps_Press","Ab_Roller"},
            {"V-Bar_Pullup","Lying_T-Bar_Row","One-Arm_Dumbbell_Row","Reverse_Machine_Flyes","Incline_Dumbbell_Curl","Hammer_Curls","Hanging_Leg_Raise"},
            {"Standing_Biceps_Cable_Curl","EZ_Bar_Reverse_Curl","Triceps_Pushdown_-_Rope_Attachment","Cable_Rope_Overhead_Triceps_Extension","Seated_Dumbbell_Palms-Up_Wrist_Curl","Seated_Dumbbell_Palms-Down_Wrist_Curl"},{}};
        int[][] sets={{4,3,3,3,3,3,3},{4,3,3,3,3,3},{4,3,3,3,4,3},{4,3,3,4,3,3,3},{4,4,3,3,3,2,3},{2,2,3,3,2,2},{}};
        String[][] reps={{"6–8","8–10","8–10","12–15","12–15","10–12","12–15"},
            {"As many as possible","6–8","10–12","15","10–12","10–15"},
            {"6–8","8–10","10–12","12","12–15","30–45 sec"},
            {"6–8","8–10","8–12","12–15","12–15","10–12","8–12"},
            {"As many as possible","8–10","10","15","10–12","12","8–12"},
            {"12–15","12–15","10–12","12–15","15–20","15–20"},{}};
        int[] durations={15,15,10,15,15,10,0};
        String[] cardioNames={"Incline walk","Incline walk","Easy cycling","Incline walk","Incline walk","Easy cycling",""};
        for(int day=0;day<7;day++){
            TrainingCards.Day plan=cards.days.get(day);
            same(plan.slots.size(),ids[day].length);same(plan.minutes,durations[day]);same(plan.cardio,cardioNames[day]);
            for(int i=0;i<ids[day].length;i++){
                TrainingCards.Slot slot=plan.slots.get(i);
                same(slot.options.get(0).id,ids[day][i]);same(slot.sets,sets[day][i]);same(slot.target,reps[day][i]);
                for(TrainingCards.Exercise pick:slot.options){
                    if(!Files.isRegularFile(app.resolve(pick.first))||!Files.isRegularFile(app.resolve(pick.second)))
                        throw new AssertionError("Missing exact paired poses for "+pick.id);
                }
            }
        }
        same(cards.days.get(0).slots.get(3).options.get(1).id,"Butterfly");
        same(cards.days.get(3).slots.get(1).options.get(1).id,"Smith_Machine_Incline_Bench_Press");
        same(cards.days.get(4).slots.get(1).options.get(1).id,"T-Bar_Row_with_Handle");
        assert_(cards.days.get(1).slots.get(0).note.contains("1 rep short"));
        assert_(cards.days.get(4).slots.get(0).note.contains("1 rep short"));
        assert_(cards.days.get(4).slots.get(2).unilateral());
        assert_(cards.days.get(3).slots.get(2).note.contains("forward"));
        TrainingCards.Day monday=cards.days.get(0);
        TrainingCards draft=new TrainingCards(date,monday,null);
        same(draft.records().length(),0);
        TrainingCards.Card first=draft.cards.get(0),flyCard=draft.cards.get(3);
        first.sets=3;first.reps="37";first.kg="20";
        flyCard.sets=2;flyCard.reps="18";
        assert_(!draft.replace(0,monday.slots.get(1).options.get(0)));
        JSONObject aggregate=draft.records().getJSONObject(0);
        same(aggregate.getInt("totalReps"),37);assert_(!aggregate.has("reps"));
        JSONObject fromCloud=SyncRecords.decode(SyncRecords.encode(new JSONArray().put(aggregate))).getJSONObject(0);
        same(fromCloud.getInt("totalReps"),37);assert_(!fromCloud.has("reps"));
        same(TrainingCards.totalReps(fromCloud),37);same(TrainingCards.totalReps(workout),32);
        ProgressMetrics combined=new ProgressMetrics(date,1);
        combined.workoutTotal(date,"Bench",3,37,20.0);same(combined.weightVolume,740.0);
        TrainingCards restoredCards=new TrainingCards(date,monday,draft.encode());
        same(restoredCards.cards.get(0).reps,"37");
        assert_(draft.replace(3,monday.slots.get(3).options.get(1)));
        same(draft.cards.get(3).sets,0);same(draft.cards.get(3).reps,"");same(draft.cards.get(3).kg,"");
        same(draft.cards.get(0).reps,"37");same(draft.records().length(),1);
        TrainingCards legDay=new TrainingCards(date,cards.days.get(2),null);
        TrainingCards.Card plank=legDay.cards.get(5);assert_(plank.slot.timed());
        plank.sets=4;plank.reps="105";assert_(!plank.ready());plank.sets=3;
        JSONObject hold=SyncRecords.decode(SyncRecords.encode(legDay.records())).getJSONObject(0);
        same(hold.getInt("totalSeconds"),105);same(hold.getInt("sets"),3);
        assert_(!hold.has("reps")&&!hold.has("totalReps")&&!hold.has("weight"));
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
