package in.vaibbhubb.workout;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class DailyExerciseChoices {
    private static final String[][] OPTIONS={
        {
            "Flat Barbell Bench Press","Incline Dumbbell Press (30° Bench)","Pec-Deck Chest Fly",
            "Seated Overhead Dumbbell Triceps Extension","Tricep Rope Pushdown",
            "Flat Dumbbell Bench Press","Machine Chest Press","Standing Cable Chest Fly",
            "Push-Ups to Near-Failure","Incline Push-Up","Straight-Bar Cable Pressdown","Close-Grip Bench Press"
        },{
            "Wide-Grip Lat Pulldown","Seated Cable Row","Straight-Arm Cable Pulldown",
            "Standing Dumbbell Curl","Rope Face Pulls",
            "Neutral-Grip Lat Pulldown","Single-Arm Cable Lat Pulldown","Assisted Pull-Up",
            "Chest-Supported Dumbbell Row","Cable Rear Delt Fly","EZ-Bar Curl","Cable Biceps Curl"
        },{
            "Barbell Back Squat","Dumbbell Romanian Deadlift (RDL)","45° Leg Press","Standing Calf Raises",
            "Goblet Squat","Machine Hack Squat","Seated Leg Extension",
            "Seated Leg Curl","Lying Leg Curl","Barbell Hip Thrust","Dumbbell Glute Bridge","Seated Calf Raise"
        },{
            "Incline Barbell Bench Press","Seated Dumbbell Shoulder Press","Dumbbell Lateral Raises",
            "Low-to-High Cable Fly","Bench Dips",
            "Incline Dumbbell Press (30° Bench)","Incline Machine Chest Press","Incline Dumbbell Fly",
            "Seated Machine Shoulder Press","Single-Arm Cable Lateral Raise","Arnold Dumbbell Press","Overhead Cable Triceps Extension"
        },{
            "Barbell Bent-Over Row","Single-Arm Dumbbell Row","Reverse Pec-Deck Rear Delt Fly",
            "Incline Dumbbell Curl","Hammer Curl (Neutral Grip)",
            "Seated Cable Row","Chest-Supported T-Bar Row","Machine Row",
            "Rope Face Pulls","Cable Rear Delt Fly","Dumbbell Preacher Curl","Dumbbell Concentration Curl"
        },{
            "Conventional Deadlift","Dumbbell Bulgarian Split Squats","Push-Ups to Near-Failure",
            "Dumbbell Lateral Raises","Trap-Bar Deadlift","Goblet Squat","Dumbbell Step-Up","Dumbbell Glute Bridge",
            "Dumbbell Reverse Lunge","Single-Arm Dumbbell Row","Dead Bug","Bird Dog"
        }
    };
    private DailyExerciseChoices(){}
    static List<String> forDay(int day){
        return day>=0&&day<OPTIONS.length?Collections.unmodifiableList(Arrays.asList(OPTIONS[day])):Collections.emptyList();
    }
    static int weekday(LocalDate date){return date.getDayOfWeek().getValue()-1;}
    static LocalDate dateInSameWeek(LocalDate anchor,int day){
        if(day<0||day>6)throw new IllegalArgumentException("Invalid weekday.");
        return anchor.plusDays(day-weekday(anchor));
    }
}
