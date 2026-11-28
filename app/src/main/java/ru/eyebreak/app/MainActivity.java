package ru.eyebreak.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.util.Patterns;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private String screen="welcome";
    private LinearLayout column,body;
    private TextView clock;
    private TextView exerciseClock;
    private int displayedExercise=-1;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TimerMachine.Mode lastMode=TimerMachine.Mode.IDLE;
    private boolean foreground,registered,ttsReady;
    private TextToSpeech speech;
    private final Runnable ticker=new Runnable(){public void run(){if(!foreground)return;Engine.advance(MainActivity.this);TimerMachine s=Engine.state(MainActivity.this);long remaining=s.remaining(SystemClock.elapsedRealtime());if(clock!=null)clock.setText(Engine.clock(remaining));if(s.mode!=lastMode){lastMode=s.mode;routeState(false);}if(screen.equals("exercise")&&s.canComplete()){int index=EyeRoutine.step(breakTotal(),remaining);if(index!=displayedExercise){render();if(s.mode==TimerMachine.Mode.BREAK)speak();}if(exerciseClock!=null)exerciseClock.setText(exerciseTimeLabel(index)+Engine.clock(EyeRoutine.stepRemaining(breakTotal(),remaining)));}ui.postDelayed(this,500);}};
    private final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){TimerMachine s=Engine.state(c);if(s.mode!=lastMode){lastMode=s.mode;routeState(false);}}};
    protected void onCreate(Bundle b){super.onCreate(b);Notices.channels(this);screen=b!=null?b.getString("screen","home"):(Engine.user(this)>=0?"home":"welcome");speech=new TextToSpeech(this,status->{ttsReady=status==TextToSpeech.SUCCESS;if(ttsReady){int result=speech.setLanguage(new Locale("ru","RU"));ttsReady=result!=TextToSpeech.LANG_MISSING_DATA&&result!=TextToSpeech.LANG_NOT_SUPPORTED;}});render();}
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("screen",screen);}
    protected void onResume(){super.onResume();foreground=true;if(!registered){registerStateReceiver();registered=true;}Engine.advance(this);routeState(true);ui.removeCallbacks(ticker);ui.post(ticker);}
    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void registerStateReceiver(){
        if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,new IntentFilter(Engine.CHANGE),Context.RECEIVER_NOT_EXPORTED);
        // Before API 33, restrict this internal broadcast to our signature permission.
        else registerReceiver(receiver,new IntentFilter(Engine.CHANGE),"ru.eyebreak.app.INTERNAL",ui);
    }
    protected void onPause(){super.onPause();foreground=false;ui.removeCallbacks(ticker);if(registered){unregisterReceiver(receiver);registered=false;}}
    protected void onDestroy(){if(speech!=null){speech.stop();speech.shutdown();}worker.shutdown();super.onDestroy();}
    protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);routeState(true);}
    private void routeState(boolean open){
        if(Engine.user(this)<0)return;TimerMachine s=Engine.state(this);lastMode=s.mode;
        if(s.mode==TimerMachine.Mode.WAITING){go("reminder");return;}
        boolean main=Arrays.asList("home","session","reminder","exercise").contains(screen);
        if(open&&s.active()&&screen.equals("home"))main=true;
        if(main){switch(s.mode){case WORK:case WORK_PAUSED:go("session");break;case BREAK:case BREAK_PAUSED:case BREAK_DONE:go("exercise");break;case IDLE:if(!screen.equals("home"))go("home");break;default:break;}}
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean contrast(){return Engine.prefs(this).getBoolean("contrast",false);}
    private int ink(){return contrast()?0xFF292321:Color.WHITE;}
    private float scale(){return Engine.prefs(this).getBoolean("large",false)?1.2f:1;}
    private TextView text(String value,float size){TextView t=new TextView(this);t.setText(value);t.setTextSize(size*scale());t.setTextColor(ink());t.setFontFeatureSettings("kern");t.setLineSpacing(dp(2),1);if(!contrast())t.setShadowLayer(dp(3),0,dp(1),0x55453D36);return t;}
    private void addText(String value,float size){TextView t=text(value,size);body.addView(t,params(-1,-2,0,0,0,12));}
    private void title(String title,String subtitle){addText(title,32);if(!subtitle.isEmpty())addText(subtitle,16);}
    private LinearLayout.LayoutParams params(int w,int h,int l,int t,int r,int b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.setMargins(dp(l),dp(t),dp(r),dp(b));return p;}
    private Button button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setTextSize(16*scale());b.setTextColor(ink());b.setAllCaps(false);b.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));b.setPadding(dp(16),dp(10),dp(16),dp(10));b.setMinHeight(dp(54));b.setMinimumHeight(dp(54));b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35FFFFFF),new Glass(dp(28),contrast(),false),null));b.setStateListAnimator(null);b.setOnClickListener(v->action.run());return b;}
    private void actionButton(String label,Runnable action){body.addView(button(label,action),params(-1,-2,0,0,0,12));}
    private LinearLayout panel(){LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(18),dp(18),dp(18),dp(18));p.setBackground(new Glass(dp(30),contrast(),false));body.addView(p,params(-1,-2,0,6,0,16));return p;}
    private void row(String heading,String sub){LinearLayout p=panel();p.addView(text(heading,19));if(!sub.isEmpty()){TextView t=text(sub,14);p.addView(t,params(-1,-2,0,6,0,0));}}
    private void go(String next){screen=next;render();}
    private void act(String command,String next){
        try{Engine.action(this,command);if(Engine.state(this).active())SessionService.send(this,"SYNC");else stopService(new Intent(this,SessionService.class));lastMode=Engine.state(this).mode;go(next);}catch(Exception e){Engine.action(this,"STOP");stopService(new Intent(this,SessionService.class));go("home");message("Не удалось запустить сессию. Попробуйте ещё раз.");}
    }
    private void render(){
        if(Engine.user(this)<0&&!Arrays.asList("welcome","login","register","recovery").contains(screen))screen="welcome";
        clock=null;exerciseClock=null;
        FrameLayout root=new FrameLayout(this);root.addView(new Glass.Backdrop(this),new FrameLayout.LayoutParams(-1,-1));
        column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);column.setPadding(dp(16),0,dp(16),dp(8));root.addView(column,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),dp(10),dp(8),dp(6));
        TextView brand=text("EyeBreak",23);bar.addView(brand,new LinearLayout.LayoutParams(0,dp(52),1));brand.setGravity(Gravity.CENTER_VERTICAL);
        Button aa=button("Aa",()->go("access"));aa.setContentDescription("Настройки доступности");bar.addView(aa,params(58,52,0,0,0,0));column.addView(bar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);column.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(8),dp(12),dp(8),dp(16));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        switch(screen){case "welcome":welcome();break;case "register":auth(true);break;case "login":auth(false);break;case "recovery":recovery();break;case "setup":setup();break;case "session":session();break;case "reminder":reminder();break;case "exercise":exercise();break;case "done":done();break;case "history":history();break;case "profile":profile();break;case "access":access();break;default:screen="home";home();}
        if(Engine.user(this)>=0&&Arrays.asList("home","history","profile","session","access").contains(screen))navigation();
        setContentView(root);
    }
    private void welcome(){
        title("Пауза для себя","EyeBreak помогает регулярно отвлекаться от экрана телефона и компьютера.");
        Space s=new Space(this);body.addView(s,params(1,90,0,0,0,0));
        row("Ваш спокойный ритм","Таймер, напоминания, короткие паузы и история. Основной сценарий работает без камеры.");
        actionButton("Создать локальный аккаунт",()->go("register"));actionButton("Войти в аккаунт",()->go("login"));
        actionButton("Начать без регистрации",()->{Engine.setUser(this,0);go("setup");});
        addText("Данные хранятся только на этом устройстве. Синхронизации с сервером нет.",13);
    }
    private EditText input(String label,boolean password){
        TextView l=text(label,14);body.addView(l,params(-1,-2,0,0,0,6));EditText e=new EditText(this);e.setId(View.generateViewId());l.setLabelFor(e.getId());e.setTextSize(16*scale());e.setTextColor(ink());e.setSingleLine(true);e.setPadding(dp(18),dp(12),dp(18),dp(12));e.setMinHeight(dp(54));e.setBackground(new Glass(dp(26),contrast(),false));e.setInputType(password?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_CLASS_TEXT);body.addView(e,params(-1,-2,0,0,0,16));return e;
    }
    private void auth(boolean register){
        title(register?"Создать аккаунт":"С возвращением",register?"Личный кабинет на этом устройстве.":"Войдите в свой локальный аккаунт.");
        EditText name=register?input("Имя",false):null;
        EditText email=input("Электронная почта",false);email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password=input("Пароль",true);
        TextView error=text("",14);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);body.addView(error,params(-1,-2,0,0,0,12));
        Button submit=button(register?"Создать аккаунт":"Войти",()->{});
        submit.setOnClickListener(v->{
            String em=email.getText().toString().trim(),nm=register?name.getText().toString().trim():"";
            if(!Patterns.EMAIL_ADDRESS.matcher(em).matches()){email.setError("Введите корректный email");email.requestFocus();return;}
            if(register&&nm.isEmpty()){name.setError("Введите имя");name.requestFocus();return;}
            if(password.length()<(register?8:1)){password.setError(register?"Не менее 8 символов":"Введите пароль");password.requestFocus();return;}
            char[] secret=password.getText().toString().toCharArray();submit.setEnabled(false);submit.setText("Подождите…");error.setText("");
            worker.execute(()->{long uid=-1;String problem=null;
                try{uid=register?Store.get(this).register(em,nm,secret):Store.get(this).login(em,secret);if(uid<0)problem="Неверная почта или пароль.";}
                catch(android.database.sqlite.SQLiteConstraintException ex){problem="Аккаунт с такой почтой уже существует.";}
                catch(Exception ex){problem="Не удалось открыть аккаунт. Попробуйте ещё раз.";}
                finally{Arrays.fill(secret,'\0');}
                long id=uid;String msg=problem;
                ui.post(()->{if(isDestroyed())return;submit.setEnabled(true);submit.setText(register?"Создать аккаунт":"Войти");if(msg!=null){error.setText(msg);return;}Engine.setUser(this,id);go(register?"setup":"home");});
            });
        });
        body.addView(submit,params(-1,-2,0,0,0,12));
        actionButton(register?"Уже есть аккаунт? Войти":"Создать аккаунт",()->go(register?"login":"register"));
        if(!register)actionButton("Не помню пароль",()->go("recovery"));
        actionButton("Назад",()->go("welcome"));
        addText("Пароль проверяется локально. Письма не отправляются.",13);
    }
    private void recovery(){title("Восстановление доступа","У MVP нет сервера и восстановления по почте.");row("Если пароль забыт","Можно использовать гостевой режим или зарегистрировать новый аккаунт с другой почтой. История прежнего аккаунта остаётся на устройстве.");actionButton("Вернуться ко входу",()->go("login"));actionButton("Продолжить как гость",()->{Engine.setUser(this,0);go("home");});}
    private void home(){
        addText("Привет, "+Store.get(this).name(Engine.user(this)),23);
        body.addView(new Space(this),params(1,70,0,0,0,0));
        addText("Ваш спокойный ритм",14);addText("EyeBreak",48);addText("Небольшая пауза, чтобы отдохнуть от экрана и вернуться к своим делам.",16);
        LinearLayout tiles=new LinearLayout(this);tiles.setOrientation(LinearLayout.HORIZONTAL);
        Button start=button("Начать сессию\n\n"+intervalLabel(Engine.workSeconds(this))+" до паузы",()->{if(Build.VERSION.SDK_INT>=33&&!Notices.allowed(this))requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},100);act("START","session");});
        Button setup=button("Мой режим\n\nПауза "+Engine.breakSeconds(this)/60+" мин.",()->go("setup"));
        start.setGravity(Gravity.BOTTOM|Gravity.START);setup.setGravity(Gravity.BOTTOM|Gravity.START);start.setBackground(new Glass(dp(30),contrast(),false));setup.setBackground(new Glass(dp(30),contrast(),false));
        LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,dp(155),1);a.setMargins(0,dp(12),dp(6),dp(14));tiles.addView(start,a);LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,dp(155),1);b.setMargins(dp(6),dp(12),0,dp(14));tiles.addView(setup,b);body.addView(tiles);
        addText("Выполнено сегодня: "+Store.get(this).todayCompleted(Engine.user(this)),14);
        if(!Notices.allowed(this))actionButton("Разрешить уведомления",this::requestNotifications);
    }
    private String intervalLabel(int s){return s<60?s+" сек.":s/60+" мин.";}
    private Spinner spinner(String label,String[] labels,int selected){
        addText(label,14);Spinner sp=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,labels){public View getView(int position,View convert,ViewGroup parent){TextView t=(TextView)super.getView(position,convert,parent);t.setTextColor(ink());t.setTextSize(17*scale());t.setPadding(dp(18),dp(10),dp(18),dp(10));return t;}};adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(adapter);sp.setSelection(selected);sp.setBackground(new Glass(dp(26),contrast(),false));sp.setMinimumHeight(dp(54));sp.setContentDescription(label);body.addView(sp,params(-1,54,0,0,0,18));return sp;
    }
    private void setup(){
        title("Когда делать паузу?","Настройте удобный интервал. Изменения применяются к следующему интервалу.");
        int[] intervals={1200,1800,2700,3600,30},durations={60,120,180,300};int selected=2,selDur=1;for(int i=0;i<intervals.length;i++)if(intervals[i]==Engine.workSeconds(this))selected=i;for(int i=0;i<durations.length;i++)if(durations[i]==Engine.breakSeconds(this))selDur=i;
        Spinner interval=spinner("Перерыв каждые",new String[]{"20 минут","30 минут","45 минут","60 минут","30 секунд — демонстрация"},selected);
        Spinner duration=spinner("Длительность перерыва",new String[]{"1 минута","2 минуты","3 минуты","5 минут"},selDur);
        Switch sound=toggle("Звуковые инструкции",Engine.prefs(this).getBoolean("sound",true));
        actionButton("Разрешение уведомлений",this::requestNotifications);
        if(Build.VERSION.SDK_INT>=31){actionButton("Точные напоминания Android",()->{try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){message("Откройте системные настройки приложения.");}});addText("Без разрешения на точные напоминания Android может задерживать сигнал в спящем режиме.",13);}
        actionButton("Сохранить режим",()->{Engine.prefs(this).edit().putInt("interval",intervals[interval.getSelectedItemPosition()]).putInt("duration",durations[duration.getSelectedItemPosition()]).putBoolean("sound",sound.isChecked()).apply();go("home");routeState(false);});
        actionButton("Назад",()->{go("home");routeState(false);});
    }
    private Switch toggle(String name,boolean initial){Switch s=new Switch(this);s.setText(name);s.setTextColor(ink());s.setTextSize(16*scale());s.setChecked(initial);s.setMinHeight(dp(56));s.setPadding(dp(16),dp(8),dp(16),dp(8));s.setBackground(new Glass(dp(24),contrast(),false));body.addView(s,params(-1,-2,0,0,0,16));return s;}
    private void timer(String label){LinearLayout p=panel();p.addView(text(label,19));clock=text(Engine.clock(Engine.state(this).remaining(SystemClock.elapsedRealtime())),62);clock.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));clock.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);p.addView(clock,params(-1,-2,0,16,0,12));p.addView(text("Без камеры · ручное подтверждение",13));}
    private void session(){
        TimerMachine s=Engine.state(this);boolean paused=s.mode==TimerMachine.Mode.WORK_PAUSED;
        title(paused?"Сессия на паузе":"Занимайтесь своими делами",paused?"Продолжите, когда будете готовы.":"EyeBreak напомнит о следующем перерыве.");
        timer("До следующего перерыва");
        actionButton(paused?"Продолжить":"Приостановить",()->act(paused?"RESUME":"PAUSE","session"));
        actionButton("Завершить сессию",()->act("STOP","home"));
        actionButton("Изменить режим",()->go("setup"));
        addText("Сессию можно продолжать с выключенным экраном. Напоминание появится в уведомлениях Android.",13);
    }
    private void reminder(){title("Время отвлечься от экрана","Небольшая спокойная пауза. Камера не нужна.");row("5 упражнений · "+Engine.breakSeconds(this)/60+" мин.","Моргание, взгляд вдаль, отдых с закрытыми глазами, смена точки взгляда и расслабление. Упражнения сменяются автоматически.");actionButton("Начать разминку",()->{act("BREAK","exercise");speak();});actionButton("Отложить на 5 минут",()->act("POSTPONE","session"));actionButton("Пропустить перерыв",()->act("SKIP","session"));actionButton("Завершить сессию",()->act("STOP","home"));}
    private long breakTotal(){return Engine.prefs(this).getLong("break_total",Engine.breakSeconds(this)*1000L);}
    private String exerciseTimeLabel(int index){return index==EyeRoutine.COUNT-1?"До завершения: ":"До следующего упражнения: ";}
    private void exercise(){
        TimerMachine s=Engine.state(this);boolean paused=s.mode==TimerMachine.Mode.BREAK_PAUSED,finished=s.mode==TimerMachine.Mode.BREAK_DONE;
        long remaining=s.remaining(SystemClock.elapsedRealtime());displayedExercise=EyeRoutine.step(breakTotal(),remaining);
        title(finished?"Разминка завершена":EyeRoutine.TITLES[displayedExercise],finished?"Время перерыва закончилось. Подтвердите выполнение, когда будете готовы.":"Упражнение "+(displayedExercise+1)+" из "+EyeRoutine.COUNT+(paused?" · пауза":""));
        if(!finished){LinearLayout instruction=panel();instruction.addView(text(EyeRoutine.INSTRUCTIONS[displayedExercise],19));exerciseClock=text(exerciseTimeLabel(displayedExercise)+Engine.clock(EyeRoutine.stepRemaining(breakTotal(),remaining)),14);instruction.addView(exerciseClock,params(-1,-2,0,12,0,0));if(displayedExercise<EyeRoutine.COUNT-1)instruction.addView(text("Далее: "+EyeRoutine.TITLES[displayedExercise+1],14),params(-1,-2,0,8,0,0));}
        timer("До конца перерыва");
        if(!finished)actionButton(paused?"Продолжить таймер":"Приостановить таймер",()->{if(speech!=null)speech.stop();act(paused?"RESUME":"PAUSE","exercise");if(paused)speak();});
        actionButton("Подтвердить выполнение",()->{if(speech!=null)speech.stop();act("COMPLETE","done");});
        if(!finished)actionButton("Озвучить упражнение",this::speak);
        actionButton("Пропустить перерыв",()->{if(speech!=null)speech.stop();act("SKIP","session");});
        addText("Все 5 этапов равномерно распределены по времени перерыва. При дискомфорте прекратите разминку. Упражнения не являются лечением заболеваний.",13);
    }
    private void speak(){if(!Engine.prefs(this).getBoolean("sound",true))return;TimerMachine s=Engine.state(this);if(!s.canComplete()||s.mode==TimerMachine.Mode.BREAK_DONE)return;int index=EyeRoutine.step(breakTotal(),s.remaining(SystemClock.elapsedRealtime()));String instruction="Упражнение "+(index+1)+" из пяти. "+EyeRoutine.TITLES[index]+". "+EyeRoutine.INSTRUCTIONS[index];if(ttsReady)speech.speak(instruction,TextToSpeech.QUEUE_FLUSH,null,"eye-exercise-"+index);else message("Русская озвучка недоступна. Текст инструкции остаётся на экране.");}
    private void done(){title("Перерыв завершён","Результат сохранён в истории.");row("Выполнено сегодня",""+Store.get(this).todayCompleted(Engine.user(this))+" перерывов");actionButton("Начать следующий интервал",()->act("NEXT","session"));actionButton("Посмотреть историю",()->go("history"));actionButton("Закончить на сегодня",()->go("home"));}
    private void history(){
        title("История перерывов","Выполненные, отложенные и пропущенные паузы.");row("Сегодня выполнено",""+Store.get(this).todayCompleted(Engine.user(this)));
        List<Store.Event> events=Store.get(this).events(Engine.user(this));if(events.isEmpty()){row("Здесь будут ваши паузы","Начните первую сессию. История сохраняется между запусками приложения.");actionButton("На главную",()->{go("home");routeState(false);});return;}
        SimpleDateFormat fmt=new SimpleDateFormat("dd.MM.yyyy  HH:mm",new Locale("ru"));for(Store.Event e:events)row(e.status,fmt.format(new Date(e.time))+(e.status.equals("Выполнен")?" · "+e.duration+" сек.":""));
    }
    private void profile(){title(Store.get(this).name(Engine.user(this)),Engine.user(this)==0?"Гостевой режим":"Локальный аккаунт EyeBreak");actionButton("Режим перерывов",()->go("setup"));actionButton("Доступность",()->go("access"));row("На вашем устройстве","История и настройки сохраняются локально. Камера не используется.");actionButton("Выйти из аккаунта",()->new AlertDialog.Builder(this).setTitle("Выйти из аккаунта?").setMessage("Текущая сессия завершится. История сохранится.").setNegativeButton("Отмена",null).setPositiveButton("Выйти",(dialog,which)->{Engine.action(this,"STOP");stopService(new Intent(this,SessionService.class));Engine.setUser(this,-1);go("welcome");}).show());}
    private void access(){
        title("Удобно пользоваться","Доступность бесплатна для всех пользователей.");Switch large=toggle("Крупный текст",Engine.prefs(this).getBoolean("large",false));Switch high=toggle("Повышенный контраст",contrast());Switch sound=toggle("Звуковые инструкции",Engine.prefs(this).getBoolean("sound",true));
        row("Без камеры","Все перерывы подтверждаются вручную. Для экранных элементов доступны подписи TalkBack.");
        actionButton("Сохранить",()->{Engine.prefs(this).edit().putBoolean("large",large.isChecked()).putBoolean("contrast",high.isChecked()).putBoolean("sound",sound.isChecked()).apply();render();});
        actionButton("Назад",()->{go(Engine.user(this)>=0?"home":"welcome");routeState(false);});
    }
    private void navigation(){LinearLayout nav=new LinearLayout(this);nav.setPadding(dp(6),dp(6),dp(6),dp(6));nav.setBackground(new Glass(dp(34),contrast(),false));String[] ids={"home","history","profile"},labels={"Главная","История","Профиль"};for(int i=0;i<3;i++){String dest=ids[i];Button b=button(labels[i],()->{go(dest);if(dest.equals("home"))routeState(false);});boolean active=screen.equals(dest)||(screen.equals("session")&&dest.equals("home"));if(active){b.setTextColor(Color.WHITE);b.setBackground(new Glass(dp(28),false,true));}b.setTextSize(13*scale());b.setPadding(dp(6),dp(8),dp(6),dp(8));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);nav.addView(b,lp);}column.addView(nav,params(-1,-2,0,6,0,0));}
    private void requestNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},100);else{try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception ignored){}}}
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override public void onBackPressed(){if(Arrays.asList("home","session","welcome").contains(screen)){super.onBackPressed();return;}go(Engine.user(this)>=0?"home":"welcome");routeState(false);}
}
