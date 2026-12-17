package in.vaibbhubb.workout;

final class SessionCatalog {
    static final class Group {
        final String title;
        final String[] exercises;
        Group(String title,String... exercises){this.title=title;this.exercises=exercises;}
    }
    private static final Group CHEST=new Group("Chest · presses and flyes",
        "Flat Barbell Bench Press","Incline Dumbbell Press (30° Bench)","Pec-Deck Chest Fly",
        "Flat Dumbbell Bench Press","Machine Chest Press","Standing Cable Chest Fly","Push-Ups to Near-Failure","Incline Push-Up");
    private static final Group UPPER_CHEST=new Group("Upper chest",
        "Incline Barbell Bench Press","Incline Dumbbell Press (30° Bench)","Low-to-High Cable Fly",
        "Incline Machine Chest Press","Feet-Elevated Push-Up","Incline Dumbbell Fly");
    private static final Group SHOULDERS=new Group("Shoulders",
        "Seated Dumbbell Shoulder Press","Dumbbell Lateral Raises","Seated Machine Shoulder Press",
        "Single-Arm Cable Lateral Raise","Standing Dumbbell Shoulder Press","Barbell Overhead Press",
        "Arnold Dumbbell Press","Dumbbell Front Raise","Reverse Pec-Deck Rear Delt Fly",
        "Rope Face Pulls","Bent-Over Dumbbell Rear Delt Raise","Cable Rear Delt Fly",
        "Chest-Supported Rear Delt Raise");
    private static final Group TRICEPS=new Group("Triceps",
        "Seated Overhead Dumbbell Triceps Extension","Tricep Rope Pushdown","Bench Dips",
        "Straight-Bar Cable Pressdown","Overhead Cable Triceps Extension","Close-Grip Bench Press");
    private static final Group LATS=new Group("Lats · back width",
        "Wide-Grip Lat Pulldown","Straight-Arm Cable Pulldown","Neutral-Grip Lat Pulldown",
        "Single-Arm Cable Lat Pulldown","Assisted Pull-Up","Single-Arm Dumbbell Row");
    private static final Group ROWS=new Group("Mid-back · rows",
        "Barbell Bent-Over Row","Seated Cable Row","Single-Arm Dumbbell Row",
        "Chest-Supported Dumbbell Row","Machine Row","Chest-Supported T-Bar Row");
    private static final Group REAR=new Group("Rear delts and upper back",
        "Rope Face Pulls","Reverse Pec-Deck Rear Delt Fly","Bent-Over Dumbbell Rear Delt Raise",
        "Cable Rear Delt Fly","Chest-Supported Rear Delt Raise");
    private static final Group BICEPS=new Group("Biceps",
        "Standing Dumbbell Curl","Incline Dumbbell Curl","Hammer Curl (Neutral Grip)",
        "EZ-Bar Curl","Cable Biceps Curl","Dumbbell Preacher Curl","Dumbbell Concentration Curl");
    private static final Group QUADS=new Group("Legs · quadriceps",
        "Barbell Back Squat","45° Leg Press","Dumbbell Bulgarian Split Squats","Goblet Squat",
        "Machine Hack Squat","Seated Leg Extension","Dumbbell Step-Up");
    private static final Group HAMSTRINGS=new Group("Legs · hamstrings",
        "Dumbbell Romanian Deadlift (RDL)","Seated Leg Curl","Lying Leg Curl",
        "Dumbbell Single-Leg Romanian Deadlift","Barbell Romanian Deadlift");
    private static final Group GLUTES=new Group("Legs · glutes",
        "Barbell Hip Thrust","Dumbbell Glute Bridge","Dumbbell Bulgarian Split Squats",
        "Cable Pull-Through","Cable Glute Kickback","Dumbbell Reverse Lunge");
    private static final Group CALVES=new Group("Legs · calves",
        "Standing Calf Raises","Seated Calf Raise","Leg Press Calf Raise","Single-Leg Standing Calf Raise");
    private static final Group POSTERIOR=new Group("Full body · posterior chain",
        "Conventional Deadlift","Dumbbell Romanian Deadlift (RDL)","Trap-Bar Deadlift",
        "Dumbbell Bulgarian Split Squats","Goblet Squat","Dumbbell Glute Bridge","Dumbbell Step-Up");
    private static final Group BODYWEIGHT=new Group("Full body · bodyweight and core",
        "Push-Ups to Near-Failure","Incline Push-Up","Bodyweight Squat",
        "Reverse Lunge","Dead Bug","Bird Dog","Cable Crunch");
    static Group[] forDay(int day){
        switch(day){
            case 0:return new Group[]{CHEST,TRICEPS,UPPER_CHEST,SHOULDERS};
            case 1:return new Group[]{LATS,ROWS,REAR,BICEPS};
            case 2:return new Group[]{QUADS,HAMSTRINGS,GLUTES,CALVES};
            case 3:return new Group[]{SHOULDERS,UPPER_CHEST,TRICEPS,CHEST};
            case 4:return new Group[]{ROWS,REAR,BICEPS,LATS};
            case 5:return new Group[]{POSTERIOR,BODYWEIGHT,SHOULDERS,GLUTES};
            default:return new Group[]{BODYWEIGHT,CHEST,ROWS,QUADS,HAMSTRINGS,GLUTES,CALVES,SHOULDERS,TRICEPS,BICEPS};
        }
    }
}

