package in.vaibbhubb.workout;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

final class DailyTrends {
    enum Metric { SETS,VOLUME,CARDIO,SLEEP,CALORIES }
    static final class Goals {
        final int sets,cardio,calories,restMask;
        final double sleep;
        Goals(int sets,int cardio,double sleep,int calories,int restMask){
            this.sets=sets;this.cardio=cardio;this.sleep=sleep;this.calories=calories;this.restMask=restMask;
        }
        boolean rest(LocalDate d){return (restMask&(1<<(d.getDayOfWeek().getValue()-1)))!=0;}
        Double target(Metric m){
            switch(m){
                case SETS:return sets>0?(double)sets:null;
                case CARDIO:return cardio>0?(double)cardio:null;
                case SLEEP:return sleep>0?sleep:null;
                case CALORIES:return calories>0?(double)calories:null;
                default:return null;
            }
        }
    }
    static final class Score {
        final boolean rest;
        final Integer points;
        final int reported,components;
        Score(boolean rest,Integer points,int reported,int components){
            this.rest=rest;this.points=points;this.reported=reported;this.components=components;
        }
    }
    final Map<Metric,Map<LocalDate,Double>> maps=new LinkedHashMap<>();
    DailyTrends(){for(Metric m:Metric.values())maps.put(m,new LinkedHashMap<>());}
    void sum(Metric m,LocalDate d,double x){put(m,d,maps.get(m).getOrDefault(d,0d)+x);}
    void put(Metric m,LocalDate d,double x){if(d!=null&&Double.isFinite(x)&&x>=0)maps.get(m).put(d,x);}
    Double get(Metric m,LocalDate d){return maps.get(m).get(d);}
    Double delta(Metric m,LocalDate d){
        Double curr=get(m,d),prev=get(m,d.minusDays(1));
        return curr==null||prev==null?null:curr-prev;
    }
    Score score(Goals g,LocalDate d){
        if(g.rest(d))return new Score(true,null,0,0);
        int n=0,k=0;double sum=0;
        for(Metric m:new Metric[]{Metric.SETS,Metric.CARDIO,Metric.SLEEP}){
            Double target=g.target(m);
            if(target==null)continue;
            n++;
            Double log=get(m,d);
            if(log!=null){k++;sum+=Math.min(1,log/target);}
        }
        return new Score(false,n>0&&n==k?(int)Math.round(100*sum/n):null,k,n);
    }
}
