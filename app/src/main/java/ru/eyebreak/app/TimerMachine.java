package ru.eyebreak.app;

/** Monotonic-clock state machine. No Android dependencies. */
public final class TimerMachine {
    public enum Mode { IDLE, WORK, WORK_PAUSED, WAITING, BREAK, BREAK_PAUSED, BREAK_DONE }
    public Mode mode = Mode.IDLE;
    public long deadline;
    public long pausedMillis;
    public long generation;

    public void startWork(long now, long duration) {
        requireDuration(duration); mode = Mode.WORK; deadline = now + duration; pausedMillis = 0; generation++;
    }
    public void startBreak(long now, long duration) {
        if (mode != Mode.WAITING) throw new IllegalStateException("Break requires a reminder");
        requireDuration(duration); mode = Mode.BREAK; deadline = now + duration; pausedMillis = 0; generation++;
    }
    public boolean advance(long now) {
        if ((mode == Mode.WORK || mode == Mode.BREAK) && now >= deadline) {
            mode = mode == Mode.WORK ? Mode.WAITING : Mode.BREAK_DONE;
            deadline = 0; pausedMillis = 0; return true;
        }
        return false;
    }
    public void pause(long now) {
        advance(now);
        if (mode == Mode.WORK || mode == Mode.BREAK) {
            pausedMillis = Math.max(0, deadline - now);
            mode = mode == Mode.WORK ? Mode.WORK_PAUSED : Mode.BREAK_PAUSED; deadline = 0;
        }
    }
    public void resume(long now) {
        if (mode == Mode.WORK_PAUSED || mode == Mode.BREAK_PAUSED) {
            mode = mode == Mode.WORK_PAUSED ? Mode.WORK : Mode.BREAK;
            deadline = now + pausedMillis; pausedMillis = 0;
        }
    }
    public long remaining(long now) {
        if (mode == Mode.WORK_PAUSED || mode == Mode.BREAK_PAUSED) return pausedMillis;
        if (mode == Mode.WORK || mode == Mode.BREAK) return Math.max(0, deadline - now);
        return 0;
    }
    public boolean running() { return mode == Mode.WORK || mode == Mode.BREAK; }
    public boolean active() { return mode != Mode.IDLE; }
    public void stop() { mode = Mode.IDLE; deadline = 0; pausedMillis = 0; }
    public boolean canComplete() { return mode == Mode.BREAK || mode == Mode.BREAK_PAUSED || mode == Mode.BREAK_DONE; }
    private void requireDuration(long duration) { if (duration <= 0 || duration > 24 * 60 * 60 * 1000L) throw new IllegalArgumentException("Invalid duration"); }
}
