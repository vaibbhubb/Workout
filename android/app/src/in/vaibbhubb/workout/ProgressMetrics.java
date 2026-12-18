package in.vaibbhubb.workout;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class ProgressMetrics {
    final LocalDate start,end;
    int mealCount,mealsWithCalories,sets,sleepNights;
    double weightVolume,kcal,protein,sleepHours;
    final Set<LocalDate> trainingDays=new LinkedHashSet<>(),calorieDays=new LinkedHashSet<>(),proteinDays=new LinkedHashSet<>();
    final Map<String,Double> bestWeight=new LinkedHashMap<>();
    final Map<LocalDate,Double> caloriesByDay=new LinkedHashMap<>();
    ProgressMetrics(LocalDate end,int days){
        if(days<=0||days>365)throw new IllegalArgumentException("Invalid progress window");
        this.end=end;this.start=end.minusDays(days-1);
    }
    boolean includes(LocalDate date){return date!=null&&!date.isBefore(start)&&!date.isAfter(end);}
    void meal(LocalDate date,Double calories,Double protein){
        if(!includes(date))return;
        mealCount++;
        if(calories!=null){
            mealsWithCalories++;kcal+=calories;calorieDays.add(date);
            caloriesByDay.put(date,caloriesByDay.getOrDefault(date,0.0)+calories);
        }
        if(protein!=null){this.protein+=protein;proteinDays.add(date);}
    }
    void workout(LocalDate date,String title,int n,int reps,Double kg){
        workoutTotal(date,title,n,n*reps,kg);
    }
    void workoutTotal(LocalDate date,String title,int n,int totalReps,Double kg){
        if(!includes(date))return;
        trainingDays.add(date);sets+=n;
        if(kg!=null&&kg>0){
            weightVolume+=kg*totalReps;
            bestWeight.put(title,Math.max(bestWeight.getOrDefault(title,0.0),kg));
        }
    }
    void sleep(LocalDate date,double hours){
        if(!includes(date))return;
        sleepNights++;sleepHours+=hours;
    }
}
