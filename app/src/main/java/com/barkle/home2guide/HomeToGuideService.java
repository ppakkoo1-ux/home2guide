package com.barkle.home2guide;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 홈 키만 가로채서 가이드 버튼(110)으로 바꿔 보낸다.
 * 다른 모든 키는 그대로 통과시킨다.
 * Shizuku가 꺼져 있으면 홈 키도 원래대로 통과시킨다.
 */
public class HomeToGuideService extends AccessibilityService {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean holding = false;
    private long downTime;
    private int deviceId;

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_HOME) {
            Injector.notePadEvent(event); // 실제 패드 장치 기억 (키는 그대로 통과)
            return false;
        }

        int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) return holding; // 길게 누를 때 반복 이벤트는 무시
            if (!Injector.shizukuReady()) return false;     // Shizuku 꺼짐 → 원래 홈 동작
            holding = true;
            downTime = event.getDownTime();
            deviceId = Injector.targetDevice(this, event.getDeviceId());
            final long dt = downTime;
            final int id = deviceId;
            final String homeFrom = Injector.describeDevice(event.getDeviceId());
            worker.execute(() -> {
                boolean ok = Injector.sendGuide(KeyEvent.ACTION_DOWN, dt, id);
                showToast((ok ? "110 전송 성공 → " : "110 전송 실패 → ") + Injector.describeDevice(id)
                        + "\n(홈 입력: " + homeFrom + ")");
            });
            return true;
        }
        if (action == KeyEvent.ACTION_UP) {
            if (!holding) return false;
            holding = false;
            final long dt = downTime;
            final int id = deviceId;
            worker.execute(() -> Injector.sendGuide(KeyEvent.ACTION_UP, dt, id));
            return true;
        }
        return holding;
    }

    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    private void showToast(String msg) {
        boolean on = getSharedPreferences(Injector.PREFS, MODE_PRIVATE).getBoolean(Injector.KEY_TOAST, true);
        if (!on) return;
        main.post(() -> android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
