package ru.eyebreak.app;

/** Five gentle screen-break activities. Timing is derived from the persisted break. */
public final class EyeRoutine {
    public static final String[] TITLES = {
        "Медленное моргание",
        "Взгляд вдаль",
        "Отдых с закрытыми глазами",
        "Смена точки взгляда",
        "Расслабленный взгляд"
    };
    public static final String[] INSTRUCTIONS = {
        "Спокойно поморгайте в удобном темпе. Закрывайте веки мягко, не зажмуривайтесь и не напрягайте глаза.",
        "Отведите взгляд от телефона или компьютера. Посмотрите на удалённый предмет, по возможности примерно в 6 метрах. Не смотрите на солнце или яркий свет.",
        "Мягко закройте глаза и спокойно подышите. Расслабьте веки. Не трите глаза и не надавливайте на них.",
        "Найдите два предмета вдалеке. Спокойно переводите взгляд с одного на другой. Двигайтесь в удобных пределах, без усилия и крайних положений.",
        "Оставьте экран в стороне. Посмотрите вдаль без напряжения, расслабьте лицо и плечи, несколько раз естественно моргните."
    };
    public static final int COUNT = 5;
    public static int step(long totalMillis, long remainingMillis) {
        if (totalMillis <= 0) throw new IllegalArgumentException("Break duration must be positive");
        long elapsed = Math.max(0, Math.min(totalMillis, totalMillis - remainingMillis));
        return (int)Math.min(COUNT - 1, elapsed * COUNT / totalMillis);
    }
    public static long stepRemaining(long totalMillis, long remainingMillis) {
        int index=step(totalMillis,remainingMillis);
        long elapsed=Math.max(0,Math.min(totalMillis,totalMillis-remainingMillis));
        long end=(totalMillis*(index+1)+COUNT-1)/COUNT;
        return Math.max(0,end-elapsed);
    }
    private EyeRoutine() {}
}
