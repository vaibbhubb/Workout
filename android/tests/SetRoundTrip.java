package in.vaibbhubb.workout;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import org.json.*;

public final class SetRoundTrip {
    public static void main(String[] args) throws Exception {
        if(args.length==0){
            SessionPlan plan=SessionPlan.blank(LocalDate.now());
            for(String title:new String[]{"Bench press","Row","Squat","Curl"}){
                SessionPlan.Slot slot=plan.add(title);
                slot.counts[0]="10"; slot.counts[1]="12";
                slot.loads[0]="20"; slot.loads[1]="25";
                slot.toggle(0,true); slot.toggle(1,true);
            }
            JSONArray saved=SessionPlan.appendOnce(new JSONArray(),plan.ledgerEntries());
            System.out.print(SyncRecords.encode(saved));
            return;
        }
        JSONObject fixture=new JSONObject(new String(System.in.readAllBytes(), StandardCharsets.UTF_8));
        JSONArray original=SyncRecords.decode(fixture.getJSONArray("before"));
        JSONArray response=fixture.getJSONArray("after");
        JSONArray merged=SyncRecords.merge(original,SyncRecords.decode(response));
        if(merged.length()!=8 || SyncRecords.pending(SyncRecords.encode(merged),response).length()!=0)
            throw new AssertionError("Unexpected duplicate or pending upload");
        for(int i=0;i<merged.length();i++){
            JSONObject set=merged.getJSONObject(i);
            boolean first=set.getString("note").startsWith("Set 1 ");
            int expected=first?10:12;
            if(set.getString("id").equals(fixture.getString("changed")))expected=14;
            if(set.getInt("reps")!=expected || set.getDouble("weight")!=(first?20:25))
                throw new AssertionError("Wrong reps or weight after merge");
        }
    }
}
