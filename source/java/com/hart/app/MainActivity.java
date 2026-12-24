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
