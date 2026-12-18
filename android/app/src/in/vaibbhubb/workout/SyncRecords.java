package in.vaibbhubb.workout;

import org.json.JSONArray;
import org.json.JSONObject;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.LinkedHashMap;
import java.util.Map;

final class SyncRecords {
    private static final DateTimeFormatter TIMESTAMP=new DateTimeFormatterBuilder().appendInstant(3).toFormatter();
    static final String LEGACY="2000-01-01T00:00:00.000Z";
    static String nowAfter(String previous){
        Instant now=Instant.now(),before=instant(previous);
        if(!now.isAfter(before.plusMillis(1)))now=before.plusMillis(1);
        return TIMESTAMP.format(now);
    }
    private static Instant instant(String stamp){
        try{return Instant.parse(stamp);}catch(Exception e){return Instant.parse(LEGACY);}
    }
    static String version(JSONObject j){
        return j==null?LEGACY:TIMESTAMP.format(instant(j.optString("updatedAt",LEGACY)));
    }
    static JSONArray encode(JSONArray local)throws Exception{
        JSONArray out=new JSONArray();
        for(int i=0;i<local.length();i++){
            JSONObject j=local.getJSONObject(i);
            String kind=cloudKind(j.optString("type"));
            String id=j.optString("id");
            if(!id.matches("[A-Za-z0-9_-]{8,128}"))throw new IllegalArgumentException("Invalid local record identifier.");
            JSONObject record=new JSONObject().put("id",id).put("kind",kind).put("updatedAt",version(j));
            if(j.optBoolean("deleted"))record.put("deleted",true).put("data",new JSONObject());
            else{
                String date=j.getString("date");LocalDate.parse(date);
                JSONObject d=new JSONObject().put("date",date).put("note",limit(j.optString("note"),500));
                switch(kind){
                    case "food":
                        d.put("dish",j.getString("title")).put("portion",j.optString("portion"));
                        optional(d,"calories_kcal",j.optString("calories"),20000);
                        optional(d,"protein_g",j.optString("protein"),1000);
                        break;
                    case "workout":
                        d.put("name",j.getString("title"));
                        if("cardio".equals(j.optString("activityType"))){
                            d.put("activityType","cardio").put("cardioMinutes",InputValues.whole(j.optString("cardioMinutes"),0,600))
                                .put("intensity",intensity(j.optString("intensity")));
                        }else{
                            d.put("sets",j.getInt("sets"));
                            if(j.has("totalSeconds"))d.put("totalSeconds",InputValues.whole(j.optString("totalSeconds"),1,3600));
                            else{
                                if(j.has("totalReps"))d.put("totalReps",j.getInt("totalReps"));else d.put("reps",j.getInt("reps"));
                                optional(d,"weightKg",j.optString("weight"),1000);
                            }
                        }
                        break;
                    case "sleep": d.put("hours",Double.parseDouble(InputValues.number(j.getString("hours"),0,24)));break;
                }
                record.put("data",d);
            }
            out.put(record);
        }
        return out;
    }
    static JSONArray decode(JSONArray remote)throws Exception{
        JSONArray out=new JSONArray();
        for(int i=0;i<remote.length();i++){
            JSONObject r=remote.getJSONObject(i);
            String id=r.getString("id");
            if(!id.matches("[A-Za-z0-9_-]{8,128}"))throw new IllegalArgumentException("Invalid sync record identifier.");
            // Reject malformed timestamps rather than treating them as a valid old update.
            String updated=TIMESTAMP.format(Instant.parse(r.getString("updatedAt")));
            String kind=r.getString("kind");
            String type=localKind(kind);
            JSONObject j=new JSONObject().put("id",id).put("type",type).put("updatedAt",updated);
            if(r.optBoolean("deleted")){out.put(j.put("deleted",true));continue;}
            JSONObject d=r.getJSONObject("data");
            String date=d.getString("date");LocalDate.parse(date);
            j.put("date",date).put("note",text(d,"note",500,false));
            switch(kind){
                case "food":
                    j.put("title",text(d,"dish",120,true)).put("portion",text(d,"portion",180,false))
                        .put("calories",remoteNumber(d,"calories_kcal",20000,false))
                        .put("protein",remoteNumber(d,"protein_g",1000,false));break;
                case "workout":
                    j.put("title",text(d,"name",160,true));
                    if("cardio".equals(d.optString("activityType"))){
                        j.put("activityType","cardio").put("cardioMinutes",InputValues.whole(d.optString("cardioMinutes"),0,600))
                            .put("intensity",intensity(d.optString("intensity")));
                    }else{
                        boolean timed=d.has("totalSeconds"),aggregated=d.has("totalReps");
                        j.put("sets",InputValues.whole(d.optString("sets"),1,timed||aggregated?4:100));
                        if(timed){
                            if(aggregated||d.has("reps")||d.has("weightKg"))throw new IllegalArgumentException("Invalid timed exercise");
                            j.put("totalSeconds",InputValues.whole(d.optString("totalSeconds"),1,3600));
                        }else{
                            j.put("weight",remoteNumber(d,"weightKg",1000,false));
                            if(aggregated)j.put("totalReps",InputValues.whole(d.optString("totalReps"),1,4000));
                            else j.put("reps",InputValues.whole(d.optString("reps"),1,1000));
                        }
                    }
                    break;
                case "sleep":
                    j.put("title","Sleep").put("hours",remoteNumber(d,"hours",24,true));break;
            }
            out.put(j);
        }
        return out;
    }
    static JSONArray pending(JSONArray encoded,JSONArray remote)throws Exception{
        Map<String,JSONObject> latest=index(remote);
        JSONArray out=new JSONArray();
        for(int i=0;i<encoded.length();i++){
            JSONObject j=encoded.getJSONObject(i),r=latest.get(j.getString("id"));
            if(r==null||version(j).compareTo(version(r))>0)out.put(j);
        }
        return out;
    }
    static JSONArray merge(JSONArray current,JSONArray remoteDecoded)throws Exception{
        Map<String,JSONObject> all=index(current);
        for(int i=0;i<remoteDecoded.length();i++){
            JSONObject r=remoteDecoded.getJSONObject(i),l=all.get(r.getString("id"));
            if(l==null||version(r).compareTo(version(l))>=0)all.put(r.getString("id"),r);
        }
        JSONArray out=new JSONArray();
        for(JSONObject j:all.values())out.put(j);
        return out;
    }
    private static Map<String,JSONObject> index(JSONArray records)throws Exception{
        Map<String,JSONObject> result=new LinkedHashMap<>();
        for(int i=0;i<records.length();i++){
            JSONObject j=records.getJSONObject(i);String id=j.getString("id");
            JSONObject old=result.get(id);
            if(old==null||version(j).compareTo(version(old))>=0)result.put(id,j);
        }
        return result;
    }
    private static String intensity(String value){
        if(!"easy".equals(value)&&!"moderate".equals(value)&&!"hard".equals(value))
            throw new IllegalArgumentException("Invalid cardio effort.");
        return value;
    }
    private static String localKind(String kind){
        switch(kind){case "food":return "meal";case "workout":return "exercise";case "sleep":return "sleep";
        default:throw new IllegalArgumentException("Unknown cloud record kind.");}
    }
    private static String cloudKind(String type){
        switch(type){case "meal":return "food";case "exercise":return "workout";case "sleep":return "sleep";
        default:throw new IllegalArgumentException("Unknown local record kind.");}
    }
    private static String text(JSONObject d,String key,int len,boolean required)throws Exception{
        String s=d.optString(key,"").trim();if((required&&s.isEmpty())||s.length()>len)
            throw new IllegalArgumentException("Invalid cloud record text.");
        return s;
    }
    private static String remoteNumber(JSONObject d,String key,int max,boolean required)throws Exception{
        if(!d.has(key)||d.isNull(key)){
            if(required)throw new IllegalArgumentException("Missing cloud record value.");
            return "";
        }
        return InputValues.number(d.optString(key),0,max);
    }
    private static String limit(String s,int max){return s.length()>max?s.substring(0,max):s;}
    private static void optional(JSONObject d,String key,String value,int max)throws Exception{
        if(!value.isEmpty())d.put(key,Double.parseDouble(InputValues.number(value,0,max)));
    }
}
