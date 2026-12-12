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
        if (event.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;

        int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) return holding; // 길게 누를 때 반복 이벤트는 무시
            if (!Injector.shizukuReady()) return false;     // Shizuku 꺼짐 → 원래 홈 동작
            holding = true;
            downTime = event.getDownTime();
            deviceId = Injector.targetDevice(this, event.getDeviceId());
            final long dt = downTime;
            final int id = deviceId;
            worker.execute(() -> Injector.sendGuide(KeyEvent.ACTION_DOWN, dt, id));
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
