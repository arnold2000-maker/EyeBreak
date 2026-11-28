package ru.eyebreak.app;

public final class TimerMachineTest {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        TimerMachine s=new TimerMachine();
        check(!s.active(),"initial idle");
        s.startWork(1000,30_000);check(s.deadline==31_000,"work deadline");
        check(s.remaining(11_000)==20_000,"remaining monotonic time");
        s.pause(11_000);check(s.mode==TimerMachine.Mode.WORK_PAUSED,"pause work");
        check(s.remaining(999_000)==20_000,"pause stops countdown");
        s.resume(1_000_000);check(s.deadline==1_020_000,"resume shifts deadline");
        check(!s.advance(1_019_999),"not due before boundary");
        check(s.advance(1_020_000),"due at exact deadline");
        check(s.mode==TimerMachine.Mode.WAITING,"work becomes reminder");
        check(!s.advance(1_100_000),"reminder is emitted once");
        s.startBreak(1_100_000,60_000);s.pause(1_120_000);
        check(s.mode==TimerMachine.Mode.BREAK_PAUSED&&s.remaining(1_200_000)==40_000,"pause break");
        s.resume(1_300_000);check(s.deadline==1_340_000,"resume break");
        check(s.advance(1_340_000)&&s.mode==TimerMachine.Mode.BREAK_DONE,"break requires confirmation after expiry");
        check(s.canComplete(),"expired break can be confirmed");
        s.stop();check(!s.active()&&!s.canComplete(),"stop clears state");
        boolean rejected=false;try{s.startBreak(0,1000);}catch(IllegalStateException e){rejected=true;}check(rejected,"cannot start break from idle");
        rejected=false;try{s.startWork(0,0);}catch(IllegalArgumentException e){rejected=true;}check(rejected,"reject zero interval");
        s.startWork(0,1000);s.pause(1000);check(s.mode==TimerMachine.Mode.WAITING,"pause on deadline cannot hide a due reminder");
        System.out.println("PASS "+checks+" timer state-machine checks");
    }
}
