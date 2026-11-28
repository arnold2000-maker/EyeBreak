package ru.eyebreak.app;

import android.app.*;
import android.content.*;
import android.os.*;

public final class SessionService extends Service {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){
        Engine.advance(SessionService.this);
        if(!Engine.state(SessionService.this).active()){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return;}
        // Android's notification chronometer provides the second-by-second display.
        getSystemService(NotificationManager.class).notify(Notices.SESSION,Notices.ongoing(SessionService.this));
        handler.postDelayed(this,1000);
    }};
    static void send(Context c,String action){Intent i=new Intent(c,SessionService.class).setAction(action);c.startForegroundService(i);}
    public void onCreate(){super.onCreate();Notices.channels(this);startForeground(Notices.SESSION,Notices.ongoing(this));}
    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&intent.getAction()!=null)Engine.action(this,intent.getAction());
        TimerMachine s=Engine.state(this);
        handler.removeCallbacks(tick);
        if(!s.active()){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        Engine.schedule(this,s);handler.post(tick);return START_STICKY;
    }
    public void onDestroy(){handler.removeCallbacks(tick);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
