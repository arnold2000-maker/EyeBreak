package ru.eyebreak.app;
import android.content.*;
public final class ReminderReceiver extends BroadcastReceiver {
    public void onReceive(Context context,Intent intent){Engine.advance(context);}
}
