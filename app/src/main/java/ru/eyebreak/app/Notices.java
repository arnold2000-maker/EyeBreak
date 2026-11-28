package ru.eyebreak.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;

final class Notices {
    static final int SESSION=100,REMINDER=101;
    static void channels(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("session","Активная сессия",NotificationManager.IMPORTANCE_LOW));
        NotificationChannel r=new NotificationChannel("reminders","Напоминания о перерывах",NotificationManager.IMPORTANCE_HIGH);r.setDescription("Паузы в запущенной вами сессии");r.enableVibration(true);n.createNotificationChannel(r);
    }
    static PendingIntent open(Context c){return PendingIntent.getActivity(c,1,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    static Notification.Action action(Context c,String title,String command){Intent i=new Intent(c,SessionService.class).setAction(command);PendingIntent p=PendingIntent.getService(c,command.hashCode(),i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Action.Builder(null,title,p).build();}
    static String title(TimerMachine.Mode m){switch(m){case WORK:return "Сессия EyeBreak";case WORK_PAUSED:return "Сессия приостановлена";case WAITING:return "Время отдохнуть от экрана";case BREAK:return "Идёт перерыв";case BREAK_PAUSED:return "Таймер перерыва приостановлен";case BREAK_DONE:return "Подтвердите выполнение перерыва";default:return "EyeBreak";}}
    static Notification ongoing(Context c){
        TimerMachine s=Engine.state(c);String text=s.running()?"Осталось "+Engine.clock(s.remaining(SystemClock.elapsedRealtime())):"Откройте приложение для продолжения";
        String heading=title(s.mode);
        if(s.mode==TimerMachine.Mode.BREAK||s.mode==TimerMachine.Mode.BREAK_PAUSED){long total=Engine.prefs(c).getLong("break_total",Engine.breakSeconds(c)*1000L);int index=EyeRoutine.step(total,s.remaining(SystemClock.elapsedRealtime()));heading=(index+1)+"/5 · "+EyeRoutine.TITLES[index];text=EyeRoutine.INSTRUCTIONS[index];}
        Notification.Builder b=new Notification.Builder(c,"session").setSmallIcon(R.drawable.ic_eye).setContentTitle(heading).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open(c)).setOngoing(true).setOnlyAlertOnce(true).addAction(action(c,"Завершить","STOP"));
        if(s.running())b.setWhen(System.currentTimeMillis()+s.remaining(SystemClock.elapsedRealtime())).setUsesChronometer(true).setChronometerCountDown(true);
        return b.build();
    }
    static boolean allowed(Context c){return Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;}
    static void reminder(Context c,TimerMachine.Mode mode){
        channels(c);if(!allowed(c))return;
        Notification.Builder b=new Notification.Builder(c,"reminders").setSmallIcon(R.drawable.ic_eye).setContentTitle(title(mode)).setContentIntent(open(c)).setAutoCancel(false).setCategory(Notification.CATEGORY_REMINDER);
        if(mode==TimerMachine.Mode.WAITING)b.setContentText("Начните паузу, отложите её или пропустите.").addAction(action(c,"Начать","BREAK")).addAction(action(c,"Через 5 мин.","POSTPONE")).addAction(action(c,"Пропустить","SKIP"));
        else b.setContentText("Таймер закончился. Выполнение подтверждается вручную.").addAction(action(c,"Выполнено","COMPLETE"));
        c.getSystemService(NotificationManager.class).notify(REMINDER,b.build());
    }
    static void clearReminder(Context c){c.getSystemService(NotificationManager.class).cancel(REMINDER);}
}
