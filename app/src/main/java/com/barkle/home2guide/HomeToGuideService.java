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
            Injector.noFallback = getSharedPreferences(Injector.PREFS, MODE_PRIVATE)
                    .getBoolean(Injector.KEY_NO_FALLBACK, true);
            final long dt = downTime;
            final int id = deviceId;
            final String homeFrom = Injector.describeDevice(event.getDeviceId());
            worker.execute(() -> {
                boolean ok = Injector.sendGuide(KeyEvent.ACTION_DOWN, dt, id);
                android.util.Log.i("Home2Guide", "home -> 110 ok=" + ok + " " + Injector.describeDevice(id));
                showToast((ok ? "110 전송 성공 → " : "110 전송 실패 → ") + Injector.describeDevice(id)
                        + (Injector.noFallback ? " [대체금지]" : " [표시없음]")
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

    private android.widget.TextView overlay;
    private final Runnable hideOverlay = () -> { if (overlay != null) overlay.setVisibility(android.view.View.GONE); };

    /** 접근성 오버레이(TYPE_ACCESSIBILITY_OVERLAY)로 어느 앱 위에서든 2초간 메시지를 보여준다. */
    private void showToast(String msg) {
        boolean on = getSharedPreferences(Injector.PREFS, MODE_PRIVATE).getBoolean(Injector.KEY_TOAST, true);
        if (!on) return;
        main.post(() -> {
            try {
                if (overlay == null) {
                    float d = getResources().getDisplayMetrics().density;
                    overlay = new android.widget.TextView(this);
                    overlay.setTextColor(0xFFFFFFFF);
                    overlay.setTextSize(13);
                    overlay.setBackgroundColor(0xCC000000);
                    overlay.setPadding((int) (12 * d), (int) (8 * d), (int) (12 * d), (int) (8 * d));
                    android.view.WindowManager.LayoutParams lp = new android.view.WindowManager.LayoutParams(
                            android.view.WindowManager.LayoutParams.WRAP_CONTENT,
                            android.view.WindowManager.LayoutParams.WRAP_CONTENT,
                            android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                            android.graphics.PixelFormat.TRANSLUCENT);
                    lp.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
                    lp.y = (int) (24 * d);
                    ((android.view.WindowManager) getSystemService(WINDOW_SERVICE)).addView(overlay, lp);
                }
                overlay.setText(msg);
                overlay.setVisibility(android.view.View.VISIBLE);
                main.removeCallbacks(hideOverlay);
                main.postDelayed(hideOverlay, 2500);
            } catch (Throwable t) {
                android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        worker.shutdownNow();
        if (overlay != null) {
            try { ((android.view.WindowManager) getSystemService(WINDOW_SERVICE)).removeView(overlay); }
            catch (Throwable ignored) {}
            overlay = null;
        }
        super.onDestroy();
    }
}
