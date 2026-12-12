package com.barkle.home2guide;

import android.content.pm.PackageManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;

import org.lsposed.hiddenapibypass.HiddenApiBypass;

import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;
import rikka.shizuku.SystemServiceHelper;

/** Shizuku(셸 권한)로 게임패드 키 이벤트를 주입한다. */
public final class Injector {
    private static final String TAG = "Home2Guide";
    public static final int GUIDE_KEYCODE = KeyEvent.KEYCODE_BUTTON_MODE; // 110
    private static final int INJECT_MODE_ASYNC = 0;

    private static Object inputManager;
    private static Method injectMethod;

    private Injector() {}

    /** Shizuku가 실행 중이고 권한이 허용됐는지. */
    public static boolean shizukuReady() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private static synchronized boolean ensure() {
        if (injectMethod != null) return true;
        if (!shizukuReady()) return false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                HiddenApiBypass.addHiddenApiExemptions("");
            }
            IBinder binder = new ShizukuBinderWrapper(SystemServiceHelper.getSystemService("input"));
            Class<?> stub = Class.forName("android.hardware.input.IInputManager$Stub");
            inputManager = stub.getMethod("asInterface", IBinder.class).invoke(null, binder);
            injectMethod = inputManager.getClass()
                    .getMethod("injectInputEvent", InputEvent.class, int.class);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "init failed", t);
            reset();
            return false;
        }
    }

    private static synchronized void reset() {
        inputManager = null;
        injectMethod = null;
    }

    public static final String PREFS = "settings";
    public static final String KEY_USE_PAD = "use_pad_device";
    public static final String KEY_TOAST = "show_toast";
    public static final String KEY_NO_FALLBACK = "no_fallback";
    /** 서비스/화면이 설정을 반영해 둔다. true면 FLAG_FALLBACK을 붙여 보낸다. */
    public static volatile boolean noFallback = true;

    /** 마지막으로 실제 게임패드 버튼(A/B 등)을 보낸 장치 ID. 접근성 서비스가 갱신한다. */
    public static volatile int lastPadDeviceId = -1;

    /** 실제(가상 아님) 게임패드에서 온 일반 패드 버튼이면 그 장치를 기억한다. */
    public static void notePadEvent(KeyEvent e) {
        if (!KeyEvent.isGamepadButton(e.getKeyCode())) return;
        if (e.getKeyCode() == GUIDE_KEYCODE) return;
        if (isGamepad(e.getDeviceId())) lastPadDeviceId = e.getDeviceId();
    }

    /** 설정에 따라 실제 패드 ID 또는 가상 장치(-1)를 돌려준다. 기본은 실제 패드. */
    public static int targetDevice(android.content.Context c, int preferred) {
        boolean usePad = c.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
                .getBoolean(KEY_USE_PAD, true);
        if (!usePad) return android.view.KeyCharacterMap.VIRTUAL_KEYBOARD;
        if (isGamepad(lastPadDeviceId)) return lastPadDeviceId;
        return findGamepadId(preferred);
    }

    public static String describeDevice(int id) {
        InputDevice d = InputDevice.getDevice(id);
        return d == null ? "장치 " + id + " (없음/가상)" : "장치 " + id + " \"" + d.getName() + "\"";
    }

    /** 내장 게임패드 장치 ID. preferred가 게임패드면 그것을 우선 사용. */
    public static int findGamepadId(int preferred) {
        if (isGamepad(preferred)) return preferred;
        for (int id : InputDevice.getDeviceIds()) {
            if (isGamepad(id)) return id;
        }
        return preferred;
    }

    private static boolean isGamepad(int id) {
        InputDevice d = InputDevice.getDevice(id);
        if (d == null || d.isVirtual()) return false;
        return (d.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD;
    }

    /** Shizuku 셸(uid shell)로 명령을 실행하고 stdout+stderr를 돌려준다. */
    public static String runShell(String cmd) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod(
                "newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
        String out = new String(p.getInputStream().readAllBytes());
        String err = new String(p.getErrorStream().readAllBytes());
        p.waitFor();
        return err.isEmpty() ? out : out + "\n[stderr]\n" + err;
    }

    /** 가이드 버튼 down 또는 up 하나를 보낸다. */
    public static boolean sendGuide(int action, long downTime, int deviceId) {
        if (!ensure()) return false;
        KeyEvent ev = new KeyEvent(
                downTime,
                SystemClock.uptimeMillis(),
                action,
                GUIDE_KEYCODE,
                0,
                0,
                deviceId,
                0,
                // FLAG_FALLBACK: 앱이 처리하지 않아도 시스템이 다른 키(HOME 등)로 대체하지 않게 한다.
                noFallback ? KeyEvent.FLAG_FALLBACK : 0,
                InputDevice.SOURCE_GAMEPAD | InputDevice.SOURCE_KEYBOARD);
        try {
            Object r = injectMethod.invoke(inputManager, ev, INJECT_MODE_ASYNC);
            return !(r instanceof Boolean) || (Boolean) r;
        } catch (Throwable t) {
            Log.e(TAG, "inject failed", t);
            reset();
            return false;
        }
    }
}
