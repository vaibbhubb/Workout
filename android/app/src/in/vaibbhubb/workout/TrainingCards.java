package in.vaibbhubb.workout;

import java.time.LocalDate;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** The approved weekly prescription. Actual activity is never pre-filled. */
final class TrainingCards {
    static final class Slot {
        final int sets;
        final String target,note,unit;
        final List<Exercise> options=new ArrayList<>();
        Slot(JSONObject j,Map<String,Exercise> byId)throws Exception{
            sets=j.getInt("sets");target=j.getString("target");note=j.optString("note");unit=j.optString("unit");
            if(sets<2||sets>4||target.isEmpty())throw new IllegalArgumentException("Invalid training prescription");
            JSONArray list=j.getJSONArray("options");
            for(int i=0;i<list.length();i++){
                Exercise x=byId.get(list.getString(i));
                if(x==null)throw new IllegalArgumentException("Missing prescribed exercise: "+list.getString(i));
                options.add(x);
            }
            if(options.isEmpty())throw new IllegalArgumentException("Missing exercise options");
        }
        boolean timed(){return "seconds".equals(unit);}
        boolean unilateral(){return "each".equals(unit);}
        String prescription(){return sets+" × "+target+(!timed()&&!target.startsWith("As ")?" reps":"")+(note.isEmpty()?"":" · "+note);}
    }
    static final class Day {
        final String title,focus,cardio;
        final int minutes;
        final List<Slot> slots=new ArrayList<>();
        Day(JSONObject json,Map<String,Exercise> byId)throws Exception{
            title=json.getString("title");focus=json.getString("focus");cardio=json.getString("cardio");minutes=json.getInt("minutes");
            JSONArray rows=json.getJSONArray("slots");for(int i=0;i<rows.length();i++)slots.add(new Slot(rows.getJSONObject(i),byId));
        }
    }
    static final class Card {
        final Slot slot;
        Exercise exercise;
        String reps="",kg="";
        int sets=0;
        Card(Slot slot,Exercise exercise){this.slot=slot;this.exercise=exercise;}
        String name(){return exercise.name;}
        boolean touched(){return sets>0||!reps.isEmpty()||!kg.isEmpty();}
        boolean ready(){try{
            if(sets<1||sets>slot.sets)return false;
            InputValues.whole(reps,1,slot.timed()?3600:4000);
            if(!kg.isEmpty())InputValues.number(kg,0,1000);
            return true;
        }catch(IllegalArgumentException e){return false;}}
    }
    static final class Exercise {
        final String id,name,group,cue,first,second;
        Exercise(String id,String name,String group,String cue,String first,String second){
            this.id=id;this.name=name;this.group=group;this.cue=cue;this.first=first;this.second=second;
        }
    }
    static final class Catalog {
        final List<Day> days=new ArrayList<>();
        Catalog(JSONObject program,JSONObject library)throws Exception{
            Map<String,Exercise> byId=new LinkedHashMap<>();
            JSONArray groups=library.getJSONArray("groups");
            for(int n=0;n<groups.length();n++){
                JSONObject group=groups.getJSONObject(n);JSONArray es=group.getJSONArray("exercises");
                for(int i=0;i<es.length();i++){
                    JSONObject e=es.getJSONObject(i);JSONArray p=e.optJSONArray("images");
                    if(p==null||p.length()<2)continue;
                    String first=p.getString(0),id=e.optString("id");
                    if(id.isEmpty())id=first.substring(first.lastIndexOf('/')+1).replaceFirst("-0\\.jpg$","");
                    byId.put(id,new Exercise(id,e.getString("name"),group.getString("id"),e.optString("cue"),first,p.getString(1)));
                }
            }
            JSONArray list=program.getJSONArray("days");if(list.length()!=7)throw new IllegalArgumentException("Missing workout days");
            for(int i=0;i<list.length();i++)days.add(new Day(list.getJSONObject(i),byId));
        }
    }
    final LocalDate date;
    final List<Card> cards=new ArrayList<>();
    private final String id;
    TrainingCards(LocalDate date,Day plan,JSONObject draft){
        this.date=date;id=draft==null?UUID.randomUUID().toString():draft.optString("id",UUID.randomUUID().toString());
        JSONArray old=draft==null?null:draft.optJSONArray("cards");
        for(int i=0;i<plan.slots.size();i++){
            Slot slot=plan.slots.get(i);Card c=new Card(slot,slot.options.get(0));
            JSONObject saved=old==null?null:old.optJSONObject(i);
            if(saved!=null)for(Exercise wanted:slot.options)if(wanted.id.equals(saved.optString("exerciseId"))){
                c.exercise=wanted;c.sets=Math.max(0,Math.min(slot.sets,saved.optInt("sets")));
                c.reps=saved.optString("amount");c.kg=slot.timed()?"":saved.optString("kg");break;
            }
            cards.add(c);
        }
    }
    boolean replace(int i,Exercise option){
        Card old=cards.get(i);
        if(option==null||option==old.exercise||!old.slot.options.contains(option))return false;
        cards.set(i,new Card(old.slot,option));return true;
    }
    JSONObject encode()throws Exception{
        JSONArray xs=new JSONArray();for(Card c:cards)xs.put(new JSONObject().put("exerciseId",c.exercise.id).put("sets",c.sets).put("amount",c.reps).put("kg",c.kg));
        return new JSONObject().put("id",id).put("cards",xs);
    }
    int completed(){int n=0;for(Card c:cards)if(c.ready())n++;return n;}
    JSONArray records()throws Exception{
        JSONArray out=new JSONArray();for(int n=0;n<cards.size();n++){
            Card c=cards.get(n);if(!c.touched())continue;
            if(!c.ready())throw new IllegalArgumentException("Choose sets and enter "+(c.slot.timed()?"total hold seconds":"total reps")+" for "+c.name()+".");
            JSONObject item=new JSONObject().put("id",id+"_"+n).put("title",c.name()).put("date",date.toString())
                .put("type","exercise").put("sets",c.sets).put("note","").put("updatedAt",SyncRecords.nowAfter(null));
            if(c.slot.timed())item.put("totalSeconds",InputValues.whole(c.reps,1,3600));
            else item.put("totalReps",InputValues.whole(c.reps,1,4000)).put("weight",c.kg.isEmpty()?"":InputValues.number(c.kg,0,1000));
            out.put(item);
        }
        return out;
    }
    static int totalReps(JSONObject e){return e.has("totalReps")?e.optInt("totalReps"):e.optInt("sets")*e.optInt("reps");}
}
