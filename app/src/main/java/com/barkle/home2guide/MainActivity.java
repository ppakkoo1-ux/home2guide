package com.barkle.home2guide;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int REQ = 1;
    private TextView status;
    private TextView lastKey;

    private final Shizuku.OnRequestPermissionResultListener permListener =
            (code, result) -> runOnUiThread(this::refresh);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        status = new TextView(this);
        status.setTextSize(16);
        root.addView(status);

        Button shizukuBtn = new Button(this);
        shizukuBtn.setText("1. Shizuku 권한 요청");
        shizukuBtn.setOnClickListener(v -> requestShizuku());
        root.addView(shizukuBtn);

        Button a11yBtn = new Button(this);
        a11yBtn.setText("2. 접근성 설정 열기 (Home2Guide 켜기)");
        a11yBtn.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(a11yBtn);

        Button testBtn = new Button(this);
        testBtn.setText("3. 가이드 버튼 테스트 전송 (2초 후)");
        testBtn.setOnClickListener(v -> testSend());
        root.addView(testBtn);

        lastKey = new TextView(this);
        lastKey.setTextSize(15);
        lastKey.setGravity(Gravity.CENTER_HORIZONTAL);
        lastKey.setPadding(0, pad, 0, 0);
        lastKey.setText("이 화면에서 받은 키: -");
        root.addView(lastKey);

        setContentView(root);
        Shizuku.addRequestPermissionResultListener(permListener);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener);
        super.onDestroy();
    }

    private void refresh() {
        boolean running;
        boolean granted;
        try {
            running = Shizuku.pingBinder();
            granted = running && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            running = false;
            granted = false;
        }
        String s = "Shizuku 실행: " + (running ? "O" : "X")
                + "\nShizuku 권한: " + (granted ? "O" : "X")
                + "\n접근성 서비스: " + (a11yEnabled() ? "O" : "X")
                + "\n\n세 항목이 모두 O면 홈 버튼 = 가이드 버튼(110)."
                + "\nShizuku가 꺼져 있으면 홈 버튼은 원래대로 동작합니다.";
        status.setText(s);
    }

    private void requestShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                Toast.makeText(this, "Shizuku가 실행 중이 아닙니다. Shizuku 앱에서 먼저 시작하세요.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "이미 허용됨", Toast.LENGTH_SHORT).show();
            } else {
                Shizuku.requestPermission(REQ);
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Shizuku 오류: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private boolean a11yEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;
        String me = new ComponentName(this, HomeToGuideService.class).flattenToString();
        for (String s : enabled.split(":")) {
            if (s.equalsIgnoreCase(me)) return true;
        }
        return false;
    }

    /** 2초 뒤 가이드 down/up을 보낸다. 이 화면이 앞에 있으면 아래에 수신 결과가 표시된다. */
    private void testSend() {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "Shizuku 권한이 필요합니다", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "2초 후 전송", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            SystemClock.sleep(2000);
            int id = Injector.findGamepadId(-1);
            long t = SystemClock.uptimeMillis();
            boolean ok = Injector.sendGuide(KeyEvent.ACTION_DOWN, t, id);
            SystemClock.sleep(80);
            ok &= Injector.sendGuide(KeyEvent.ACTION_UP, t, id);
            final boolean result = ok;
            runOnUiThread(() -> Toast.makeText(this,
                    result ? "전송 성공 (장치 ID " + id + ")" : "전송 실패",
                    Toast.LENGTH_SHORT).show());
        }).start();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            lastKey.setText("이 화면에서 받은 키: " + KeyEvent.keyCodeToString(event.getKeyCode())
                    + " (" + event.getKeyCode() + ")\n장치 ID " + event.getDeviceId()
                    + ", 소스 0x" + Integer.toHexString(event.getSource()));
        }
        return super.dispatchKeyEvent(event);
    }
}
