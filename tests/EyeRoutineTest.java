package ru.eyebreak.app;
public final class EyeRoutineTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        check(EyeRoutine.TITLES.length==5&&EyeRoutine.INSTRUCTIONS.length==5,"five complete exercises");
        for(long total:new long[]{60_000,120_000,180_000,300_000}){
            for(int step=0;step<5;step++){
                long elapsed=step*total/5;
                check(EyeRoutine.step(total,total-elapsed)==step,"step boundary "+total+"/"+step);
                check(EyeRoutine.stepRemaining(total,total-elapsed)==total/5,"step duration");
            }
            check(EyeRoutine.step(total,0)==4,"clamp completed routine to last exercise");
            check(EyeRoutine.stepRemaining(total,0)==0,"finished countdown");
        }
        check(EyeRoutine.step(60_000,48_001)==0,"millisecond before next exercise");
        check(EyeRoutine.step(60_000,48_000)==1,"next exercise starts at boundary");
        check(EyeRoutine.step(60_000,99_000)==0,"clamp future remaining time");
        TimerMachine timer=new TimerMachine();timer.startWork(0,1000);timer.advance(1000);timer.startBreak(1000,60_000);timer.pause(14_000);
        long remaining=timer.remaining(900_000);check(EyeRoutine.step(60_000,remaining)==1,"paused routine keeps current exercise");
        timer.resume(900_000);check(EyeRoutine.step(60_000,timer.remaining(900_000))==1,"resume keeps same exercise");
        check(EyeRoutine.step(60_000,timer.remaining(911_000))==2,"advance after resume");
        boolean invalid=false;try{EyeRoutine.step(0,0);}catch(IllegalArgumentException e){invalid=true;}check(invalid,"reject invalid duration");
        System.out.println("PASS "+checks+" exercise-sequence checks");
    }
}
