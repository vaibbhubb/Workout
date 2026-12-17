package in.vaibbhubb.workout;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.UUID;

final class SessionPlan {
    static final int MAX_EXERCISES=12;
    final String id;
    final LocalDate date;
    final ArrayList<Slot> slots=new ArrayList<>();
    private SessionPlan(String id,LocalDate date){this.id=id;this.date=date;}
    static SessionPlan blank(LocalDate date){return new SessionPlan(UUID.randomUUID().toString(),date);}
    static SessionPlan restore(JSONObject draft,LocalDate date)throws Exception{
        if(draft==null)return blank(date);
        if(!LocalDate.parse(draft.getString("date")).equals(date))throw new IllegalArgumentException("Draft date mismatch.");
        String id=draft.getString("id");
        UUID.fromString(id);
        SessionPlan p=new SessionPlan(id,date);
        JSONArray data=draft.getJSONArray("slots");
        if(data.length()>MAX_EXERCISES)throw new IllegalArgumentException("Too many exercises.");
        for(int i=0;i<data.length();i++){
            JSONObject j=data.getJSONObject(i);
            String key=j.getString("id");
            UUID.fromString(key);
            String title=j.getString("title");
            if(p.contains(title)||p.slots.stream().anyMatch(s->s.id.equals(key)))throw new IllegalArgumentException("Duplicate exercise.");
            Slot slot=new Slot(key,title);
            slot.setPlanned(j.getInt("planned"));
            slot.checked=j.optInt("checked")&((1<<slot.planned)-1);
            slot.reps=j.optString("reps","");
            slot.weight=j.optString("weight","");
            for(int n=0;n<3;n++){
                slot.counts[n]=j.optString("r"+n,slot.reps);
                slot.loads[n]=j.optString("w"+n,slot.weight);
            }
            p.slots.add(slot);
        }
        return p;
    }
    JSONObject encode()throws Exception{
        JSONArray data=new JSONArray();
        for(Slot s:slots)data.put(new JSONObject().put("id",s.id).put("title",s.title)
            .put("planned",s.planned).put("checked",s.checked).put("reps",s.reps).put("weight",s.weight).put("r0",s.count(0)).put("w0",s.load(0)).put("r1",s.count(1)).put("w1",s.load(1)).put("r2",s.count(2)).put("w2",s.load(2)));
        return new JSONObject().put("id",id).put("date",date.toString()).put("slots",data);
    }
    boolean contains(String name){for(Slot s:slots)if(s.title.equals(name))return true;return false;}
    Slot add(String name){
        if(slots.size()>=MAX_EXERCISES)throw new IllegalArgumentException("Choose at most "+MAX_EXERCISES+" exercises for one session.");
        if(contains(name))throw new IllegalArgumentException("That exercise is already in this session.");
        Slot slot=new Slot(UUID.randomUUID().toString(),name);slots.add(slot);return slot;
    }
    int planned(){int n=0;for(Slot s:slots)n+=s.planned;return n;}
    int checked(){int n=0;for(Slot s:slots)n+=s.done();return n;}
    boolean complete(){return planned()>0&&checked()==planned();}
    String celebration(){return complete()?"Yayy, proud of you Vaibhav!":"";}
    JSONArray ledgerEntries()throws Exception{
        JSONArray rows=new JSONArray();
        for(Slot s:slots){
            int count=s.done();
            if(count==0)continue;
            for(int i=0;i<s.planned;i++){
                if(!s.done(i))continue;
                try{
                    int reps=InputValues.whole(s.count(i).trim(),1,1000);
                    String weight=s.load(i).trim();
                    if(!weight.isEmpty())weight=InputValues.number(weight,0,1000);
                    rows.put(new JSONObject().put("id","session_"+id+"_"+s.id+"_"+i).put("type","exercise")
                        .put("title",s.title).put("date",date.toString()).put("sets",1).put("reps",reps)
                        .put("weight",weight).put("note","Set "+(i+1)+" of "+s.planned));
                }catch(IllegalArgumentException e){throw new IllegalArgumentException(s.title+" • Set "+(i+1)+" • "+e.getMessage());}
            }
        }
        if(rows.length()==0)throw new IllegalArgumentException("Tick at least one completed set to save.");
        return rows;
    }
    static JSONArray appendOnce(JSONArray current,JSONArray batch)throws Exception{
        JSONArray out=new JSONArray();
        java.util.HashSet<String> ids=new java.util.HashSet<>();
        for(int i=0;i<current.length();i++){
            JSONObject j=current.getJSONObject(i);
            ids.add(j.getString("id"));out.put(j);
        }
        for(int i=0;i<batch.length();i++){
            JSONObject j=batch.getJSONObject(i);
            if(ids.add(j.getString("id"))){
                j.put("updatedAt",SyncRecords.nowAfter(SyncRecords.LEGACY));
                out.put(j);
            }
        }
        return out;
    }
    static final class Slot{
        final String id,title;
        int planned=2,checked=0;
        String reps="",weight="";
        final String[] counts=new String[3],loads=new String[3];
        String count(int i){return counts[i]==null?reps:counts[i];}
        String load(int i){return loads[i]==null?weight:loads[i];}
        Slot(String id,String title){
            if(title.trim().isEmpty()||title.length()>160)throw new IllegalArgumentException("Invalid exercise.");
            this.id=id;this.title=title;
        }
        void setPlanned(int count){
            if(count!=2&&count!=3)throw new IllegalArgumentException("Choose two or three sets.");
            planned=count;checked&=(1<<count)-1;
        }
        int done(){return Integer.bitCount(checked);}
        boolean done(int i){return (checked&(1<<i))!=0;}
        void toggle(int i,boolean value){
            if(i<0||i>=planned)throw new IllegalArgumentException("Set is not planned.");
            if(value)checked|=1<<i;else checked&=~(1<<i);
        }
    }
}
