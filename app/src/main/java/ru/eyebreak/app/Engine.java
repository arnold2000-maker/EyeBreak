package ru.eyebreak.app;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;

// Persist the timer state before registering alarms or switching accounts.
@android.annotation.SuppressLint("ApplySharedPref")
final class Engine {
    static final String CHANGE="ru.eyebreak.app.STATE_CHANGED";
    static long user(Context c){return c.getSharedPreferences("app",0).getLong("user",-1);}
    static void setUser(Context c,long id){c.getSharedPreferences("app",0).edit().putLong("user",id).commit();}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("profile_"+user(c),0);}
    static int workSeconds(Context c){return prefs(c).getInt("interval",45*60);}
    static int breakSeconds(Context c){return prefs(c).getInt("duration",120);}
    private static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,0);}
    static synchronized TimerMachine state(Context c){
        SharedPreferences p=prefs(c);TimerMachine s=new TimerMachine();
        if(p.getInt("boot",-1)!=boot(c))return s;
        try{s.mode=TimerMachine.Mode.valueOf(p.getString("mode","IDLE"));}catch(IllegalArgumentException ignored){}
        s.deadline=p.getLong("deadline",0);s.pausedMillis=p.getLong("remaining",0);s.generation=p.getLong("generation",0);return s;
    }
    private static void save(Context c,TimerMachine s){prefs(c).edit().putString("mode",s.mode.name()).putLong("deadline",s.deadline).putLong("remaining",s.pausedMillis).putLong("generation",s.generation).putInt("boot",boot(c)).commit();}
    static synchronized boolean advance(Context c){
        TimerMachine s=state(c);if(!s.advance(SystemClock.elapsedRealtime()))return false;
        save(c,s);cancelAlarm(c);Notices.reminder(c,s.mode);broadcast(c);return true;
    }
    static synchronized void action(Context c,String action){
        if(user(c)<0)return;
        advance(c);TimerMachine s=state(c);long now=SystemClock.elapsedRealtime();
        switch(action){
            case "START":if(s.active())return;s.startWork(now,workSeconds(c)*1000L);break;
            case "NEXT":if(s.active())return;s.startWork(now,workSeconds(c)*1000L);break;
            case "PAUSE":if(!s.running())return;s.pause(now);break;
            case "RESUME":if(s.mode!=TimerMachine.Mode.WORK_PAUSED&&s.mode!=TimerMachine.Mode.BREAK_PAUSED)return;s.resume(now);break;
            case "BREAK":if(s.mode!=TimerMachine.Mode.WAITING)return;s.startBreak(now,breakSeconds(c)*1000L);prefs(c).edit().putLong("break_total",breakSeconds(c)*1000L).commit();break;
            case "POSTPONE":if(s.mode!=TimerMachine.Mode.WAITING)return;Store.get(c).record(user(c),"Отложен",0);s.startWork(now,5*60*1000L);break;
            case "SKIP":if(s.mode!=TimerMachine.Mode.WAITING&&!s.canComplete())return;Store.get(c).record(user(c),"Пропущен",0);s.startWork(now,workSeconds(c)*1000L);break;
            case "COMPLETE":if(!s.canComplete())return;long total=prefs(c).getLong("break_total",breakSeconds(c)*1000L);int actual=(int)Math.max(0,(total-s.remaining(now))/1000);Store.get(c).record(user(c),"Выполнен",actual);s.stop();break;
            case "STOP":s.stop();break;
            default:return;
        }
        save(c,s);Notices.clearReminder(c);schedule(c,s);broadcast(c);
    }
    static void broadcast(Context c){c.sendBroadcast(new Intent(CHANGE).setPackage(c.getPackageName()));}
    private static PendingIntent alarmIntent(Context c){return PendingIntent.getBroadcast(c,200,new Intent(c,ReminderReceiver.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    static void cancelAlarm(Context c){((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(alarmIntent(c));}
    static void schedule(Context c,TimerMachine s){
        cancelAlarm(c);if(!s.running())return;
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms()){
            try{a.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,s.deadline,alarmIntent(c));return;}catch(SecurityException ignored){}
        }
        a.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,s.deadline,alarmIntent(c));
    }
    static String clock(long millis){long secs=(millis+999)/1000;return String.format(java.util.Locale.ROOT,"%02d:%02d",secs/60,secs%60);}
}
