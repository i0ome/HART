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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("HART");
        title.setTextSize(42);
        title.setTextColor(Color.BLACK);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView version = new TextView(this);
        version.setText("1.1");
        version.setTextSize(16);
        version.setTextColor(Color.GRAY);
        version.setGravity(Gravity.CENTER);
        root.addView(version);

        setContentView(root);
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
