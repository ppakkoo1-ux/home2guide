package com.barkle.home2guide;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** GitHub Releases(latest)의 빌드 번호와 비교해 새 APK를 받아 설치한다. */
public final class Updater {
    private static final String VERSION_URL =
            "https://github.com/ppakkoo1-ux/home2guide/releases/download/latest/version.txt";
    private static final String APK =
            "https://github.com/ppakkoo1-ux/home2guide/releases/download/latest/Home2Guide.apk";

    private Updater() {}

    public static long currentVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (Exception e) {
            return 0;
        }
    }

    /** silent=true면 최신일 때 아무것도 표시하지 않는다. */
    public static void check(Activity a, boolean silent) {
        new Thread(() -> {
            long remote = -1;
            String error = null;
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(VERSION_URL).openConnection();
                con.setInstanceFollowRedirects(true);
                con.setUseCaches(false);
                con.setConnectTimeout(8000);
                con.setReadTimeout(8000);
                int code = con.getResponseCode();
                if (code != 200) throw new Exception("HTTP " + code);
                String body;
                try (InputStream in = con.getInputStream()) {
                    body = new String(in.readAllBytes()).trim();
                }
                remote = Long.parseLong(body);
            } catch (Exception e) {
                error = e.getClass().getSimpleName() + ": " + e.getMessage();
            }
            final String err = error;
            final long r = remote;
            final long cur = currentVersion(a);
            a.runOnUiThread(() -> {
                if (a.isFinishing()) return;
                if (r < 0) {
                    if (!silent) Toast.makeText(a, "업데이트 확인 실패\n" + err, Toast.LENGTH_LONG).show();
                } else if (r > cur) {
                    new AlertDialog.Builder(a)
                            .setTitle("업데이트")
                            .setMessage("새 버전(빌드 " + r + ")이 있습니다. 현재 빌드 " + cur + ".\n설치할까요?")
                            .setPositiveButton("설치", (d, w) -> download(a))
                            .setNegativeButton("나중에", null)
                            .show();
                } else if (!silent) {
                    Toast.makeText(a, "최신 버전입니다 (빌드 " + cur + ")", Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    private static void download(Activity a) {
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, "이 앱의 '출처를 알 수 없는 앱 설치'를 허용한 뒤 다시 누르세요",
                    Toast.LENGTH_LONG).show();
            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + a.getPackageName())));
            return;
        }
        Toast.makeText(a, "다운로드 중...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(APK).openConnection();
                con.setInstanceFollowRedirects(true);
                con.setConnectTimeout(10000);
                con.setReadTimeout(30000);

                PackageInstaller pi = a.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params =
                        new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(a.getPackageName());
                int id = pi.createSession(params);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    try (InputStream in = con.getInputStream();
                         OutputStream out = s.openWrite("base.apk", 0, -1)) {
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        s.fsync(out);
                    }
                    Intent cb = new Intent(a, InstallReceiver.class);
                    PendingIntent pend = PendingIntent.getBroadcast(a, id, cb,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                    s.commit(pend.getIntentSender());
                }
            } catch (Exception e) {
                a.runOnUiThread(() ->
                        Toast.makeText(a, "다운로드 실패: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
