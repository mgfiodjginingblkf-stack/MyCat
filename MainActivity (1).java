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
        EditText input;
        TextToSpeech tts;
        final Handler h = new Handler(Looper.getMainLooper());
        float d, dir = 1, t = 0, yarn = -1;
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
                    .setSmallIcon(android.R.drawable.star_on).setContentTitle("القطة شغالة")
                    .setContentText("دوس هنا عشان تقفلها").setContentIntent(stop).build());

            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            d = getResources().getDisplayMetrics().density;
            tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("ar")); tts.setPitch(1.6f); } });

            cat = new CatView(this);
            catPos = params((int) (130 * d), (int) (70 * d), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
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
            h.postDelayed(ball, 40000);
            h.postDelayed(() -> say("مياو! دوس عليا وكلمني"), 1000);
        }

        final Runnable ball = new Runnable() {             // yarn every 40 seconds
            public void run() { yarn = 0; h.postDelayed(this, 40000); }
        };

        final Runnable tick = new Runnable() {
            public void run() {
                t += 0.15f;
                if (yarn >= 0) { yarn++; if (yarn > 200) yarn = -1; }
                else if (++frames % 3 == 0) {               // slow walk
                    int max = getResources().getDisplayMetrics().widthPixels - catPos.width;
                    catPos.x += (int) (dir * 4);
                    if (catPos.x > max) dir = -1;
                    if (catPos.x < 0) dir = 1;
                    wm.updateViewLayout(cat, catPos);
                }
                cat.invalidate();
                h.postDelayed(this, 50);
            }
        };

        class CatView extends View {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            CatView(Context c) { super(c); }
            void oval(Canvas c, float x, float y, float rx, float ry, int color) {
                p.setStyle(Paint.Style.FILL); p.setColor(color);
                c.drawOval(x - rx, y - ry, x + rx, y + ry, p);
            }
            void shape(Canvas c, float extra, int color) {
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(6 + extra * 2);
                Path tail = new Path();
                tail.moveTo(18, 45); tail.quadTo(0, 36, 8 + (float) Math.sin(t) * 4, 14);
                c.drawPath(tail, p);
                p.setStrokeWidth(9 + extra * 2);
                float s = (float) Math.sin(t * 2) * 3;
                c.drawLine(24, 50, 24 + s, 62, p); c.drawLine(42, 50, 42 - s, 62, p);
                oval(c, 33, 45, 20 + extra, 13 + extra, color);
                oval(c, 54, 30, 17 + extra, 15 + extra, color);
                for (int side = -1; side <= 1; side += 2) {
                    Path ear = new Path();
                    ear.moveTo(54 + side * 15, 25); ear.lineTo(54 + side * 13, 6 - extra); ear.lineTo(54 + side * 3, 18); ear.close();
                    p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(1 + extra * 2); p.setColor(color);
                    c.drawPath(ear, p);
                }
            }
            @Override protected void onDraw(Canvas c) {
                c.scale(d, d);
                c.save();
                if (dir < 0 && yarn < 0) c.scale(-1, 1, 65, 0);
                shape(c, 3, Color.WHITE);
                shape(c, 0, Color.BLACK);
                for (int side = -1; side <= 1; side += 2) {
                    float ex = 56 + side * 7;
                    oval(c, ex, 29, 4.5f, 4, Color.rgb(255, 210, 0));
                    oval(c, ex, 29, 1.1f, 3.6f, Color.BLACK);
                    p.setColor(Color.LTGRAY); p.setStrokeWidth(0.8f);
                    c.drawLine(56 + side * 4, 36, 56 + side * 20, 34, p);
                    c.drawLine(56 + side * 4, 38, 56 + side * 19, 40, p);
                }
                oval(c, 56, 35, 2, 1.5f, Color.rgb(255, 130, 150));
                c.restore();
                if (yarn >= 0) {                              // the yarn ball
                    float x = 95 + (float) Math.abs(Math.sin(yarn / 12)) * 22;
                    oval(c, x, 54, 11, 11, Color.rgb(230, 60, 110));
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(Color.WHITE);
                    for (int i = 0; i < 3; i++) c.drawArc(x - 9, 45, x + 9, 63, yarn * 9 + i * 120, 80, false, p);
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
            if (tts != null) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cat");
            h.postDelayed(hide, 5000);
        }

        void closeChat() { if (input != null) { wm.removeView(input); input = null; } }

        void openChat() {
            if (input != null) { closeChat(); return; }
            input = new EditText(this);
            input.setHint("اكتب أو استخدم مايك الكيبورد");
            input.setBackgroundColor(Color.WHITE); input.setTextColor(Color.BLACK);
            input.setSingleLine(); input.setImeOptions(EditorInfo.IME_ACTION_SEND);
            input.setOnEditorActionListener((v, a, e) -> {
                String s = v.getText().toString().trim();
                closeChat();
                if (!s.isEmpty()) command(s);
                return true;
            });
            inputPos = params(-1, -2, 0);
            inputPos.y = (int) (100 * d);
            wm.addView(input, inputPos);
            input.requestFocus();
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
                say("مياو! أنا تمام، وإنت؟");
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
