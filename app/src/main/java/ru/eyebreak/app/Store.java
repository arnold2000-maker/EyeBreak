package ru.eyebreak.app;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.util.Base64;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.util.*;

final class Store extends SQLiteOpenHelper {
    private static Store instance;
    static synchronized Store get(Context c) { if (instance == null) instance = new Store(c.getApplicationContext()); return instance; }
    private Store(Context c) { super(c, "eyebreak.db", null, 1); }
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE accounts (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT UNIQUE NOT NULL, name TEXT NOT NULL, salt TEXT NOT NULL, hash TEXT NOT NULL)");
        db.execSQL("CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, status TEXT NOT NULL, time INTEGER NOT NULL, duration INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX history_user_time ON history(user_id,time)");
    }
    public void onUpgrade(SQLiteDatabase db, int a, int b) { throw new IllegalStateException("Unsupported database migration"); }
    synchronized long register(String email, String name, char[] password) throws Exception {
        byte[] salt = new byte[16]; new SecureRandom().nextBytes(salt);
        ContentValues v = new ContentValues(); v.put("email", email.trim().toLowerCase(Locale.ROOT)); v.put("name", name.trim());
        v.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP)); v.put("hash", Base64.encodeToString(hash(password, salt), Base64.NO_WRAP));
        return getWritableDatabase().insertOrThrow("accounts", null, v);
    }
    synchronized long login(String email, char[] password) throws Exception {
        try (Cursor c = getReadableDatabase().query("accounts", new String[]{"id","salt","hash"}, "email=?", new String[]{email.trim().toLowerCase(Locale.ROOT)}, null, null, null)) {
            if (!c.moveToFirst()) { hash(password, new byte[16]); return -1; }
            byte[] expected = Base64.decode(c.getString(2), Base64.NO_WRAP);
            return MessageDigest.isEqual(expected, hash(password, Base64.decode(c.getString(1), Base64.NO_WRAP))) ? c.getLong(0) : -1;
        }
    }
    private byte[] hash(char[] password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, 120000, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
    synchronized String name(long uid) {
        if (uid == 0) return "Гость";
        try (Cursor c = getReadableDatabase().query("accounts", new String[]{"name"}, "id=?", new String[]{""+uid}, null, null, null)) { return c.moveToFirst() ? c.getString(0) : "Участник"; }
    }
    synchronized void record(long uid, String status, int seconds) {
        ContentValues v = new ContentValues(); v.put("user_id",uid);v.put("status",status);v.put("time",System.currentTimeMillis());v.put("duration",seconds);
        getWritableDatabase().insertOrThrow("history",null,v);
    }
    synchronized List<Event> events(long uid) {
        List<Event> result = new ArrayList<>();
        try(Cursor c = getReadableDatabase().query("history",new String[]{"status","time","duration"},"user_id=?",new String[]{""+uid},null,null,"time DESC, id DESC","100")) {
            while(c.moveToNext()) result.add(new Event(c.getString(0),c.getLong(1),c.getInt(2)));
        } return result;
    }
    synchronized int todayCompleted(long uid) {
        Calendar cal=Calendar.getInstance();cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
        try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM history WHERE user_id=? AND status='Выполнен' AND time>=?",new String[]{""+uid,""+cal.getTimeInMillis()})){c.moveToFirst();return c.getInt(0);}
    }
    static final class Event { final String status;final long time;final int duration;Event(String s,long t,int d){status=s;time=t;duration=d;} }
}
