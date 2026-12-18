package in.vaibbhubb.workout;

import java.time.LocalDate;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Four dated slots. Untouched slots do not become history. */
final class TrainingCards {
    static final int COUNT=4;
    static final class Card {
        String name,reps="",kg="";
        int sets=0;
        Card(String name){this.name=name;}
        boolean touched(){return sets>0||!reps.isEmpty()||!kg.isEmpty();}
        boolean ready(){try{
            if(sets<1||sets>4)return false;
            InputValues.whole(reps,1,4000);
            if(!kg.isEmpty())InputValues.number(kg,0,1000);
            return true;
        }catch(IllegalArgumentException e){return false;}}
    }
    static final class Exercise {
        final String name,group,cue,first,second;
        Exercise(String name,String group,String cue,String first,String second){
            this.name=name;this.group=group;this.cue=cue;this.first=first;this.second=second;
        }
        String assetKey(){return first;}
    }
    static final class Catalog {
        final Map<String,Exercise> all=new LinkedHashMap<>();
        final List<List<String>> days=new ArrayList<>();
        Catalog(JSONObject routine,JSONObject library){
            Map<String,String> groups=new HashMap<>();
            JSONArray gl=library.optJSONArray("groups");
            if(gl!=null)for(int n=0;n<gl.length();n++){
                JSONObject g=gl.optJSONObject(n);if(g==null)continue;
                JSONArray es=g.optJSONArray("exercises");if(es==null)continue;
                for(int i=0;i<es.length();i++){
                    JSONObject e=es.optJSONObject(i);if(e==null)continue;
                    JSONArray p=e.optJSONArray("images");if(p==null||p.length()<2||e.optBoolean("hold"))continue;
                    Exercise x=new Exercise(e.optString("name"),g.optString("id"),e.optString("cue"),p.optString(0),p.optString(1));
                    all.put(x.name,x);groups.put(x.assetKey(),x.group);
                }
            }
            for(String key:new String[]{"tuesday","monday","wednesday","thursday","friday","saturday","sunday"}){
                List<String> day=new ArrayList<>();days.add(day);
                JSONObject d=routine.optJSONObject(key);if(d==null)continue;
                JSONArray es=d.optJSONArray("exercises");if(es==null)continue;
                String facePull="",curl="";
                for(int i=0;i<es.length();i++){
                    JSONObject e=es.optJSONObject(i);if(e==null)continue;
                    JSONArray images=e.optJSONArray("img");String img=images==null?e.optString("img"):images.optString(0);
                    String name=e.optString("name"),file="guides/"+img+"-0.jpg";
                    String group=groups.getOrDefault(file,originalGroup(img));
                    if("hip-hinge-diagram".equals(img)){name="Romanian deadlift";group="hamstrings";}
                    else if(!group.isEmpty())all.put(name,new Exercise(name,group,e.optString("cue"),file,"guides/"+img+"-1.jpg"));
                    if("tuesday".equals(key)){
                        if("Face_Pull".equals(img))facePull=name;
                        if("Dumbbell_Bicep_Curl".equals(img))curl=name;
                        if(i<2&&all.containsKey(name))day.add(name);
                    }else if(day.size()<COUNT&&all.containsKey(name))day.add(name);
                }
                if("tuesday".equals(key)){
                    if(all.containsKey(facePull))day.add(facePull);
                    if(all.containsKey(curl))day.add(curl);
                }
            }
        }
        private static String originalGroup(String img){
            switch(img){
                case "Butterfly":case "Low_Cable_Crossover":case "Barbell_Incline_Bench_Press_-_Medium_Grip": return "chest";
                case "Bent_Over_Barbell_Row":case "Straight-Arm_Pulldown":return "back";
                case "Face_Pull":return "shoulders";
                case "Incline_Dumbbell_Curl":return "biceps";
                case "Bench_Dips":return "triceps";
                case "Barbell_Deadlift":return "hamstrings";
                default:return "";
            }
        }
        List<Exercise> choices(String current){
            Exercise selected=all.get(current);List<Exercise> out=new ArrayList<>();
            if(selected==null)return out;
            out.add(selected);Set<String> unique=new HashSet<>();unique.add(selected.assetKey());
            for(Exercise ex:all.values())if(selected.group.equals(ex.group)&&unique.add(ex.assetKey()))out.add(ex);
            String movement=movement(selected);
            out.subList(1,out.size()).sort(Comparator.comparingInt(x->movement(x).equals(movement)?0:1));
            return out;
        }
        Exercise alternative(List<Exercise> choices,int index,boolean next){
            if(choices.size()<2)return null;
            int dest=Math.floorMod(index+(next?1:-1),choices.size());return choices.get(dest);
        }
        private static String movement(Exercise e){
            String n=e.name.toLowerCase(Locale.ROOT);
            if(n.contains("pulldown"))return "pulldown";
            if(n.contains("row"))return "row";
            if(n.contains("fly"))return "fly";
            if(n.contains("curl"))return "curl";
            if(n.contains("calf raise"))return "raise";
            if(n.contains("press")||n.contains("push-up"))return "press";
            if(n.contains("deadlift"))return "hinge";
            if(n.contains("squat"))return "squat";
            return n;
        }
    }
    final LocalDate date;
    final List<Card> cards=new ArrayList<>();
    final List<String> origins;
    private final String id;
    TrainingCards(LocalDate date,List<String> defaults,JSONObject draft,Catalog catalog){
        this.date=date;origins=new ArrayList<>(defaults);id=draft==null?UUID.randomUUID().toString():draft.optString("id",UUID.randomUUID().toString());
        JSONArray old=draft==null?null:draft.optJSONArray("cards");
        for(int i=0;i<defaults.size();i++){
            String initial=defaults.get(i);Card c=new Card(initial);
            JSONObject saved=old==null?null:old.optJSONObject(i);
            if(saved!=null){
                Exercise wanted=catalog.all.get(saved.optString("name")), origin=catalog.all.get(initial);
                if(wanted!=null&&origin!=null&&wanted.group.equals(origin.group)){
                    c.name=wanted.name;c.sets=Math.max(0,Math.min(4,saved.optInt("sets")));
                    c.reps=saved.optString("totalReps");c.kg=saved.optString("kg");
                }
            }
            cards.add(c);
        }
    }
    boolean replace(int i,Exercise option,Catalog catalog){
        Card old=cards.get(i);Exercise current=catalog.all.get(old.name);
        if(current==null||option==null||!current.group.equals(option.group)||current.assetKey().equals(option.assetKey()))return false;
        for(int k=0;k<cards.size();k++)if(k!=i){
            Exercise other=catalog.all.get(cards.get(k).name);
            if(other!=null&&other.assetKey().equals(option.assetKey()))return false;
        }
        cards.set(i,new Card(option.name));return true;
    }
    JSONObject encode()throws Exception{
        JSONArray xs=new JSONArray();for(Card c:cards)xs.put(new JSONObject().put("name",c.name).put("sets",c.sets).put("totalReps",c.reps).put("kg",c.kg));
        return new JSONObject().put("id",id).put("cards",xs);
    }
    int completed(){int n=0;for(Card c:cards)if(c.ready())n++;return n;}
    JSONArray records()throws Exception{
        JSONArray out=new JSONArray();for(int n=0;n<cards.size();n++){
            Card c=cards.get(n);if(!c.touched())continue;
            if(!c.ready())throw new IllegalArgumentException("Choose sets and enter total reps for "+c.name+".");
            out.put(new JSONObject().put("id",id+"_"+n).put("title",c.name).put("date",date.toString())
                .put("type","exercise").put("sets",c.sets).put("totalReps",InputValues.whole(c.reps,1,4000))
                .put("weight",c.kg.isEmpty()?"":InputValues.number(c.kg,0,1000)).put("note","").put("updatedAt",SyncRecords.nowAfter(null)));
        }
        return out;
    }
    static String heading(int day,JSONObject routineDay){
        if(routineDay==null)return "Rest day";
        if(day==0)return "Pull day";
        if(day==1)return "Push day";
        String title=routineDay.optString("dayTitle","Workout");
        int dash=title.indexOf(" — ");return dash<0?title:title.substring(dash+3);
    }
    static String focus(int day,JSONObject routineDay){
        if(day==0)return "Back Width & Biceps";
        if(day==1)return "Heavy Chest & Triceps";
        return routineDay.optString("focus");
    }
    static int totalReps(JSONObject e){return e.has("totalReps")?e.optInt("totalReps"):e.optInt("sets")*e.optInt("reps");}
}
