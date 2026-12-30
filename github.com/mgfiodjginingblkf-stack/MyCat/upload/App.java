package com.example.mycat;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    @Override protected void onResume() {
        super.onResume();
        if (!Settings.canDrawOverlays(this)) {          // ask: draw over other apps
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        startForegroundService(new Intent(this, CatService.class));
        finish();
    }

    public static class CatService extends Service {
        WindowManager wm;
        WindowManager.LayoutParams catPos, bubblePos, inputPos;
        CatView cat;
        TextView bubble;
        View input;
        int next = 0;
        TextToSpeech tts;
        final Handler h = new Handler(Looper.getMainLooper());
        float d, dir = 1, t = 0, ball = -1;
        int frames = 0;

        @Override public IBinder onBind(Intent i) { return null; }

        WindowManager.LayoutParams params(int w, int ht, int flags) {
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, ht,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.LEFT;
            return p;
        }

        @Override public void onCreate() {
            super.onCreate();
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("cat", "Cat", NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop = PendingIntent.getService(this, 0,
                    new Intent(this, CatService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
            startForeground(1, new Notification.Builder(this, "cat")
                    .setSmallIcon(android.R.drawable.star_on).setContentTitle("أنا شغال")
                    .setContentText("دوس هنا عشان تقفلها").setContentIntent(stop).build());

            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            d = getResources().getDisplayMetrics().density;
            tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("ar")); tts.setPitch(1.6f); } });

            cat = new CatView(this);
            catPos = params((int) (110 * d), (int) (150 * d), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            catPos.x = 100; catPos.y = (int) (400 * d);
            cat.setOnTouchListener(new View.OnTouchListener() {
                float sx, sy; int ox, oy; boolean moved;
                public boolean onTouch(View v, MotionEvent e) {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        sx = e.getRawX(); sy = e.getRawY(); ox = catPos.x; oy = catPos.y; moved = false;
                    } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        float dx = e.getRawX() - sx, dy = e.getRawY() - sy;
                        if (Math.hypot(dx, dy) > 10 * d) moved = true;
                        if (moved) { catPos.x = (int) (ox + dx); catPos.y = (int) (oy + dy); wm.updateViewLayout(cat, catPos); }
                    } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) openChat();
                    return true;
                }
            });
            wm.addView(cat, catPos);
            h.post(tick);
            h.postDelayed(play, 40000);
            h.postDelayed(love, 2000);
        }

        final String[] LOVE = (
            "بحبك يا رانيا ❤|رانيا إنتي أحلى حاجة في يومي|وحشتيني يا رانيا|ضحكتك بتنور دنيتي|" +
            "إنتي أماني يا رانيا|قلبي معاكي دايماً|يا رانيا إنتي عمري|من غيرك اليوم ناقص|" +
            "إنتي دعوتي المستجابة|رانيا يا أغلى الناس|عيونك حكاية مابتخلصش|إنتي سكر حياتي|" +
            "بفكر فيكي دلوقتي|ربنا يخليكي ليا|إنتي نصي التاني|كل يوم بحبك أكتر|" +
            "صوتك راحتي|رانيا إنتي فرحتي|مفيش زيك في الدنيا|إنتي أجمل صدفة|" +
            "قلبي اختارك إنتي|خليكي جنبي على طول|إنتي بيتي وراحتي|يا قمر حياتي|" +
            "اسمك أحلى اسم عندي|معاكي الوقت بيطير|إنتي حلم واتحقق|بموت في ضحكتك|" +
            "رانيا إنتي الحب كله|وجودك نعمة|إنتي الوحيدة في قلبي|أنا محظوظ بيكي|" +
            "نفسي أشوفك حالاً|إنتي ورد أيامي|حضنك وطني|يا روح قلبي|" +
            "بحبك قد السما|إنتي اللي مالية عيني|كلامك بيطمني|هفضل أحبك العمر كله|" +
            "صباحك ومساكي فل يا رانيا|إنتي أحلى نصيب|قلبي بيدق باسمك|زعلك غالي عليا|" +
            "إنتي ضهري وسندي|رانيا يا ست البنات|مكانك في قلبي محجوز|إنتي هدية ربنا ليا|" +
            "عايز أكبر معاكي|بحب تفاصيلك كلها|إنتي أحلى من القمر|يومي بيحلى بيكي|" +
            "مهما أقول مش كفاية|إنتي حبيبتي وصاحبتي|رانيا أنا ليكي|أول وآخر حبي إنتي"
            ).split("\\|");

        final Runnable love = new Runnable() {              // new love note every 30 seconds
            public void run() {
                if (input == null) say(LOVE[next++ % LOVE.length]);
                h.postDelayed(this, 30000);
            }
        };

        final Runnable play = new Runnable() {              // football every 40 seconds
            public void run() { ball = 0; h.postDelayed(this, 40000); }
        };

        final Runnable tick = new Runnable() {
            public void run() {
                t += 0.15f;
                if (ball >= 0) { ball++; if (ball > 200) ball = -1; }
                else {                                      // slow walk
                    int max = getResources().getDisplayMetrics().widthPixels - catPos.width;
                    catPos.x += (int) (dir * 3);
                    if (catPos.x > max) dir = -1;
                    if (catPos.x < 0) dir = 1;
                    wm.updateViewLayout(cat, catPos);
                }
                cat.invalidate();
                h.postDelayed(this, 50);
            }
        };

        class CatView extends View {                        // the sticker + the ball
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            final Bitmap pic = BitmapFactory.decodeResource(getResources(), R.drawable.sticker);
            CatView(Context c) { super(c); }
            @Override protected void onDraw(Canvas c) {
                c.scale(d, d);
                float w = 140f * pic.getWidth() / pic.getHeight();
                float left = (110 - w) / 2;
                float kick = ball >= 0 ? (float) Math.abs(Math.sin(ball * Math.PI / 20)) : 0;
                float hop = ball >= 0 ? (1 - kick) * 4 : (float) Math.abs(Math.sin(t * 2)) * 5;
                c.save();
                if (ball >= 0) c.rotate(-(1 - kick) * 5, 55, 150);
                c.drawBitmap(pic, null, new RectF(left, 8 - hop, left + w, 148 - hop), p);
                c.restore();
                if (ball >= 0) {                            // bounces on his foot
                    float x = left + w * 0.82f, y = 132 - kick * 55;
                    p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); c.drawCircle(x, y, 10, p);
                    p.setColor(Color.BLACK); c.drawCircle(x, y, 3.5f, p);
                    for (int i = 0; i < 5; i++) {
                        double a = ball * 0.2 + i * 1.256;
                        c.drawCircle(x + (float) Math.cos(a) * 7.5f, y + (float) Math.sin(a) * 7.5f, 2, p);
                    }
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); c.drawCircle(x, y, 10, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
        }

        final Runnable hide = () -> { if (bubble != null) { wm.removeView(bubble); bubble = null; } };

        void say(String text) {                             // chat box above the cat
            h.removeCallbacks(hide); hide.run();
            bubble = new TextView(this);
            bubble.setText(text); bubble.setTextColor(Color.BLACK); bubble.setBackgroundColor(Color.WHITE);
            bubble.setPadding(24, 16, 24, 16); bubble.setMaxWidth((int) (240 * d));
            bubblePos = params(-2, -2, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            bubblePos.x = catPos.x; bubblePos.y = Math.max(0, catPos.y - (int) (60 * d));
            wm.addView(bubble, bubblePos);
            if (tts != null && !Arrays.asList(LOVE).contains(text)) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cat");
            h.postDelayed(hide, 6000);
        }

        void closeChat() { if (input != null) { wm.removeView(input); input = null; } }

        void button(LinearLayout box, String label, Runnable action) {
            Button b = new Button(this);
            b.setText(label);
            b.setOnClickListener(v -> { closeChat(); action.run(); });
            box.addView(b);
        }

        void open(String... packages) {
            for (String name : packages) {
                Intent i = getPackageManager().getLaunchIntentForPackage(name);
                if (i != null) { go(i); return; }
            }
            say("التطبيق ده مش متسطب");
        }

        void openChat() {                                   // menu + command box
            if (input != null) { closeChat(); return; }
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(Color.WHITE);
            button(box, "واتساب", () -> open("com.whatsapp", "com.whatsapp.w4b"));
            button(box, "فيسبوك", () -> open("com.facebook.katana", "com.facebook.lite"));
            button(box, "يوتيوب", () -> open("com.google.android.youtube"));
            button(box, "ماسنجر", () -> open("com.facebook.orca", "com.facebook.mlite"));
            button(box, "الكاميرا", () -> go(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));
            EditText e = new EditText(this);
            e.setHint("اكتب أمر");
            e.setTextColor(Color.BLACK); e.setSingleLine(); e.setImeOptions(EditorInfo.IME_ACTION_SEND);
            e.setOnEditorActionListener((v, a, k) -> {
                String s = v.getText().toString().trim();
                closeChat();
                if (!s.isEmpty()) command(s);
                return true;
            });
            box.addView(e);
            button(box, "إغلاق القايمة", () -> {});
            button(box, "اقفل البرنامج", this::stopSelf);
            input = box;
            inputPos = params((int) (260 * d), -2, 0);
            inputPos.gravity = Gravity.CENTER;
            wm.addView(input, inputPos);
        }

        void go(Intent i) {
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Exception e) { say("مقدرتش أفتحها"); }
        }

        void command(String s) {                            // works offline except search
            AudioManager au = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (s.startsWith("افتح ")) {
                String name = s.substring(5).trim().toLowerCase();
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0)) {
                    if (r.loadLabel(getPackageManager()).toString().toLowerCase().contains(name)) {
                        say("حاضر");
                        go(getPackageManager().getLaunchIntentForPackage(r.activityInfo.packageName));
                        return;
                    }
                }
                say("مش لاقية تطبيق اسمه " + name);
            } else if (s.contains("الكشاف")) {
                try {
                    CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
                    cm.setTorchMode(cm.getCameraIdList()[0], !s.contains("اطف"));
                    say("تمام");
                } catch (Exception e) { say("الكشاف مش راضي"); }
            } else if (s.contains("علي الصوت") || s.contains("وطي الصوت")) {
                au.adjustStreamVolume(AudioManager.STREAM_MUSIC, s.contains("علي") ?
                        AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
                say("تمام");
            } else if (s.startsWith("منبه ")) {             // منبه 7:30
                try {
                    String[] a = s.substring(5).trim().split(":");
                    go(new Intent(AlarmClock.ACTION_SET_ALARM)
                            .putExtra(AlarmClock.EXTRA_HOUR, Integer.parseInt(a[0]))
                            .putExtra(AlarmClock.EXTRA_MINUTES, a.length > 1 ? Integer.parseInt(a[1]) : 0));
                    say("ظبطت المنبه");
                } catch (Exception e) { say("اكتب مثلاً: منبه 7:30"); }
            } else if (s.startsWith("اتصل ")) {
                go(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(s.substring(5)))));
            } else if (s.startsWith("حمل ") || s.startsWith("دور ")) {
                say("هدورلك، واختار إنت التحميل");
                go(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(s.substring(4)))));
            } else if (s.contains("الساعة")) {
                say("الساعة " + new SimpleDateFormat("h:mm", Locale.US).format(new Date()));
            } else if (s.contains("ازيك") || s.contains("عامل")) {
                say("أنا تمام طول ما رانيا بخير");
            } else say("جرب: افتح ... / شغل الكشاف / منبه 7:30 / اتصل ... / حمل ... / الساعة");
        }

        @Override public int onStartCommand(Intent i, int f, int id) {
            if (i != null && "stop".equals(i.getAction())) stopSelf();
            return START_NOT_STICKY;
        }

        @Override public void onDestroy() {
            h.removeCallbacksAndMessages(null);
            hide.run(); closeChat();
            wm.removeView(cat);
            tts.shutdown();
            super.onDestroy();
        }
    }
}
