package com.hart.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * ============================================================
 *  HART — ملف البرمجة
 * ============================================================
 *  هذا هو الملف الذي تبرمج فيه التطبيق.
 *  التطبيق الآن فاضي: شاشة واحدة مكتوب فيها HART.
 *
 *  ابدأ برمجتك داخل دالة onCreate تحت تعليق:
 *      «ابدأ برمجتك هنا»
 *
 *  قسم التحديثات في آخر الملف جاهز ولا يحتاج تعديل:
 *  يفحص version.json في مستودع HART، وإذا وجد نسخة أحدث
 *  ينزّل HART.apk.b64 ويثبّتها فوق النسخة الحالية.
 * ============================================================
 */
public class MainActivity extends Activity {

    // رابط ملف التحديثات في المستودع
    private static final String UPDATE_URL =
            "https://raw.githubusercontent.com/i0ome/HART/main/version.json";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ========================================================
        // ابدأ برمجتك هنا
        // ========================================================
        package com.example.musicvault;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.media.MediaPlayer;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private PlaybackService service;
    private boolean bound = false;
    private List<SongItem> songs = new ArrayList<>();

    private final ServiceConnection conn = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((PlaybackService.LocalBinder) binder).getService();
            bound = true;
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            bound = false;
            service = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        File root = new File(getExternalFilesDir(null), "MySongs");
        songs = LibraryOrganizer.scanAndSort(root);

        Intent intent = new Intent(this, PlaybackService.class);
        startService(intent);
        bindService(intent, conn, BIND_AUTO_CREATE);

        Button btnPlay = findViewById(R.id.btnPlay);
        Button btnPause = findViewById(R.id.btnPause);
        Button btnStop = findViewById(R.id.btnStop);

        btnPlay.setOnClickListener(v -> {
            if (!bound) return;
            if (songs.isEmpty()) {
                Toast.makeText(this, "لا توجد ملفات داخل MySongs", Toast.LENGTH_SHORT).show();
                return;
            }
            SongItem s = songs.get(0);
            service.playFile(s.filePath, s.title);
        });

        btnPause.setOnClickListener(v -> {
            if (!bound) return;
            if (service.isPlaying()) service.pausePlayback();
            else service.resumePlayback();
        });

        btnStop.setOnClickListener(v -> {
            if (bound) service.stopPlayback();
        });
    }

    @Override
    protected void onDestroy() {
        if (bound) {
            unbindService(conn);
            bound = false;
        }
        super.onDestroy();
    }

    // --- نموذج الأغنية ---
    public static class SongItem {
        public final String title, folder, filePath;

        public SongItem(String title, String folder, String filePath) {
            this.title = title;
            this.folder = folder;
            this.filePath = filePath;
        }
    }

    // --- ترتيب الملفات محلياً ---
    public static class LibraryOrganizer {
        public static List<SongItem> scanAndSort(File rootDir) {
            List<SongItem> results = new ArrayList<>();
            if (rootDir == null || !rootDir.exists()) return results;
            collect(rootDir, "عام", results);
            results.sort(Comparator
                    .comparing((SongItem s) -> s.folder.toLowerCase(Locale.ROOT))
                    .thenComparing(s -> s.title.toLowerCase(Locale.ROOT)));
            return results;
        }

        private static void collect(File dir, String folder, List<SongItem> out) {
            File[] files = dir.listFiles();
            if (files == null) return;
            for (File f : files) {
                if (f.isDirectory()) collect(f, f.getName(), out);
                else if (isAudio(f.getName())) out.add(new SongItem(f.getName(), folder, f.getAbsolutePath()));
            }
        }

        private static boolean isAudio(String name) {
            String l = name.toLowerCase(Locale.ROOT);
            return l.endsWith(".mp3") || l.endsWith(".m4a") || l.endsWith(".wav") || l.endsWith(".ogg");
        }
    }

    // --- خدمة التشغيل في الخلفية ---
    public static class PlaybackService extends Service {
        public static final String CHANNEL_ID = "music_channel";
        public static final int NOTIF_ID = 101;

        private final IBinder binder = new LocalBinder();
        private MediaPlayer player;
        private String currentTitle = "لا يوجد تشغيل";
        private boolean prepared = false;

        public class LocalBinder extends Binder {
            public PlaybackService getService() { return PlaybackService.this; }
        }

        @Override
        public void onCreate() {
            super.onCreate();
            createChannel();
            player = new MediaPlayer();
            player.setOnCompletionListener(mp -> stopPlayback());
        }

        public void playFile(String path, String title) {
            try {
                player.reset();
                player.setDataSource(path);
                player.prepare();
                player.start();
                prepared = true;
                currentTitle = title;
                startForeground(NOTIF_ID, buildNotif(title, true));
            } catch (IOException e) {
                prepared = false;
            }
        }

        public void pausePlayback() {
            if (prepared && player.isPlaying()) {
                player.pause();
                updateNotif(currentTitle, false);
            }
        }

        public void resumePlayback() {
            if (prepared && !player.isPlaying()) {
                player.start();
                updateNotif(currentTitle, true);
            }
        }

        public void stopPlayback() {
            if (player != null && prepared) {
                player.stop();
                player.reset();
                prepared = false;
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }

        public boolean isPlaying() {
            return prepared && player != null && player.isPlaying();
        }

        private void updateNotif(String title, boolean playing) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotif(title, playing));
        }

        private Notification buildNotif(String title, boolean playing) {
            return new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setContentTitle(title)
                    .setContentText(playing ? "يعمل في الخلفية" : "متوقف مؤقتاً")
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .setOngoing(playing)
                    .build();
        }

        private void createChannel() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "تشغيل الصوت", NotificationManager.IMPORTANCE_LOW);
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.createNotificationChannel(ch);
            }
        }

        @Override
        public IBinder onBind(Intent intent) { return binder; }

        @Override
        public void onDestroy() {
            if (player != null) { player.release(); player = null; }
            super.onDestroy();
        }
    }
}

        // ========================================================
        // نهاية برمجتك
        // ========================================================

        checkForUpdate();
    }

    // ============================================================
    // قسم التحديثات — جاهز، لا تعدّله إلا إذا احتجت
    // ============================================================

    private void checkForUpdate() {
        new Thread(() -> {
            try {
                String json = downloadText(UPDATE_URL + "?t=" + System.currentTimeMillis());
                JSONObject o = new JSONObject(json);
                int newCode = o.optInt("versionCode", -1);
                String newName = o.optString("versionName", "");
                String apkUrl = o.optString("apkUrl", "");
                String notes = o.optString("notes", "");
                int currentCode = getPackageManager()
                        .getPackageInfo(getPackageName(), 0).versionCode;
                if (newCode > currentCode && apkUrl.startsWith("https://")) {
                    runOnUiThread(() -> new AlertDialog.Builder(this)
                            .setTitle("تحديث جديد " + newName)
                            .setMessage(notes)
                            .setPositiveButton("حدّث الآن", (d, w) -> downloadAndInstall(apkUrl))
                            .setNegativeButton("لاحقًا", null)
                            .show());
                }
            } catch (Exception ignored) {
                // لا إنترنت أو المستودع غير جاهز بعد: التطبيق يكمل عادي
            }
        }).start();
    }

    private void downloadAndInstall(String apkUrl) {
        Toast.makeText(this, "جارٍ تنزيل التحديث…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                File dir = new File(getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "HART.apk");
                if (apkUrl.endsWith(".b64")) {
                    String b64 = downloadText(apkUrl + "?t=" + System.currentTimeMillis())
                            .replaceAll("\\s", "");
                    byte[] apk = Base64.decode(b64, Base64.DEFAULT);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(apk);
                    }
                } else {
                    try (InputStream in = open(apkUrl);
                         FileOutputStream fos = new FileOutputStream(out)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                }
                runOnUiThread(() -> {
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(
                            HartFileProvider.uriFor("HART.apk"),
                            "application/vnd.android.package-archive");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        "تعذّر تنزيل التحديث", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private InputStream open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        return c.getInputStream();
    }

    private String downloadText(String url) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(open(url), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
}
