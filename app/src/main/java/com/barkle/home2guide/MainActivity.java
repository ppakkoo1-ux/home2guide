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

        Button bootBtn = new Button(this);
        bootBtn.setText("Shizuku 부팅 자동시작 권한 주기 (PC 대신)");
        bootBtn.setOnClickListener(v -> grantShizukuBootPermission());
        root.addView(bootBtn);

        android.widget.CheckBox padBox = new android.widget.CheckBox(this);
        padBox.setText("110을 실제 패드 명의로 보내기 (끄면 가상 장치)");
        android.content.SharedPreferences prefs = getSharedPreferences(Injector.PREFS, MODE_PRIVATE);
        padBox.setChecked(prefs.getBoolean(Injector.KEY_USE_PAD, true));
        padBox.setOnCheckedChangeListener((b, checked) ->
                prefs.edit().putBoolean(Injector.KEY_USE_PAD, checked).apply());
        root.addView(padBox);

        android.widget.CheckBox fbBox = new android.widget.CheckBox(this);
        fbBox.setText("110에 대체 금지 표시 붙이기 (끄면 처리 안 된 110이 홈으로 바뀔 수 있음)");
        fbBox.setChecked(prefs.getBoolean(Injector.KEY_NO_FALLBACK, true));
        fbBox.setOnCheckedChangeListener((b, checked) ->
                prefs.edit().putBoolean(Injector.KEY_NO_FALLBACK, checked).apply());
        root.addView(fbBox);

        android.widget.CheckBox toastBox = new android.widget.CheckBox(this);
        toastBox.setText("홈 누를 때 확인 메시지 표시 (다른 앱에서도)");
        toastBox.setChecked(prefs.getBoolean(Injector.KEY_TOAST, true));
        toastBox.setOnCheckedChangeListener((b, checked) ->
                prefs.edit().putBoolean(Injector.KEY_TOAST, checked).apply());
        root.addView(toastBox);

        Button testBtn = new Button(this);
        testBtn.setText("3. 가이드 버튼 테스트 전송 (2초 후)");
        testBtn.setOnClickListener(v -> testSend());
        root.addView(testBtn);

        Button diagBtn = new Button(this);
        diagBtn.setText("진단: 홈 키 관련 시스템 설정 찾기");
        diagBtn.setOnClickListener(v -> runDiagnostics());
        root.addView(diagBtn);

        Button exp1 = new Button(this);
        exp1.setText("실험1: 오딘 허용 목록에 Home2Guide 추가");
        exp1.setOnClickListener(v -> experiment(1));
        root.addView(exp1);

        Button exp2 = new Button(this);
        exp2.setText("실험2: 홈 오작동 방지 끄기 (prevent_press_home_accidentally=0)");
        exp2.setOnClickListener(v -> experiment(2));
        root.addView(exp2);

        Button restore = new Button(this);
        restore.setText("실험 설정 원래대로 되돌리기");
        restore.setOnClickListener(v -> experiment(0));
        root.addView(restore);

        Button gaOff = new Button(this);
        gaOff.setText("실험: 오딘 GameAssistant 접근성 잠시 끄기");
        gaOff.setOnClickListener(v -> toggleGameAssistant(false));
        root.addView(gaOff);

        Button gaOn = new Button(this);
        gaOn.setText("GameAssistant 접근성 되돌리기");
        gaOn.setOnClickListener(v -> toggleGameAssistant(true));
        root.addView(gaOn);

        Button logStartBtn = new Button(this);
        logStartBtn.setText("로그 시작 (시험 직전에 누르기)");
        logStartBtn.setOnClickListener(v -> clearLog());
        root.addView(logStartBtn);

        Button logBtn = new Button(this);
        logBtn.setText("로그 수집 (DroidDeck에서 홈 눌러본 직후에)");
        logBtn.setOnClickListener(v -> collectLog());
        root.addView(logBtn);

        Button dumpBtn = new Button(this);
        dumpBtn.setText("분석용: 펌웨어 파일을 Download/home2guide_dump로 복사");
        dumpBtn.setOnClickListener(v -> dumpFirmware());
        root.addView(dumpBtn);

        Button updBtn = new Button(this);
        updBtn.setText("업데이트 확인 (현재 빌드 " + Updater.currentVersion(this) + ")");
        updBtn.setOnClickListener(v -> Updater.check(this, false));
        root.addView(updBtn);

        lastKey = new TextView(this);
        lastKey.setTextSize(15);
        lastKey.setGravity(Gravity.CENTER_HORIZONTAL);
        lastKey.setPadding(0, pad, 0, 0);
        lastKey.setText("이 화면에서 받은 키: -");
        root.addView(lastKey);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        Shizuku.addRequestPermissionResultListener(permListener);
        if (savedInstanceState == null) Updater.check(this, true);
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
                + "\nShizuku 부팅 자동시작 권한: " + (shizukuHasBootPermission() ? "O" : "X")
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

    private static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final String WSS = "android.permission.WRITE_SECURE_SETTINGS";

    private boolean shizukuHasBootPermission() {
        try {
            return getPackageManager().checkPermission(WSS, SHIZUKU_PKG)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Shizuku의 셸 권한으로 `pm grant`를 실행해 Shizuku 자신에게 WRITE_SECURE_SETTINGS를 준다. */
    private void grantShizukuBootPermission() {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        new Thread(() -> {
            String msg;
            try {
                java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod(
                        "newProcess", String[].class, String[].class, String.class);
                m.setAccessible(true);
                Process p = (Process) m.invoke(null,
                        new String[]{"pm", "grant", SHIZUKU_PKG, WSS}, null, null);
                String err = new String(p.getErrorStream().readAllBytes()).trim();
                int code = p.waitFor();
                msg = (code == 0 && shizukuHasBootPermission())
                        ? "완료. 이제 Shizuku 설정에서 '부팅 시 시작'을 켜세요."
                        : "실패 (코드 " + code + ") " + err;
            } catch (Throwable t) {
                Throwable c = t.getCause() != null ? t.getCause() : t;
                msg = "실패: " + c;
            }
            final String m2 = msg;
            runOnUiThread(() -> {
                Toast.makeText(this, m2, Toast.LENGTH_LONG).show();
                refresh();
            });
        }).start();
    }

    private static final String DIAG_SCRIPT =
            "P='home|key|button|odin|ayn|gamepad|nav|double|press|guide'\n"
            + "echo '== settings system'; settings list system | grep -iE \"$P\"\n"
            + "echo '== settings secure'; settings list secure | grep -iE \"$P\"\n"
            + "echo '== settings global'; settings list global | grep -iE \"$P\"\n"
            + "echo '== getprop'; getprop | grep -iE \"$P\"\n"
            + "echo '== packages'; pm list packages | grep -iE 'ayn|odin|handheld|gamepad|game|launcher|button'\n"
            + "echo '== accessibility'; settings get secure enabled_accessibility_services\n"
            + "echo '== build'; getprop ro.build.display.id; getprop ro.product.model\n";

    /** Shizuku로 시스템 설정을 훑어 홈 키 관련 항목을 보여준다(읽기만 함). */
    private void runDiagnostics() {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "검사 중...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String out;
            try {
                out = Injector.runShell(DIAG_SCRIPT);
            } catch (Throwable t) {
                Throwable c = t.getCause() != null ? t.getCause() : t;
                out = "실패: " + c;
            }
            final String text = out;
            runOnUiThread(() -> showText("진단 결과", text));
        }).start();
    }

    private static final String[] EXP_KEYS =
            {"app_whiteList", "display_app_whiteList", "prevent_press_home_accidentally"};

    private static String sysGet(String key) throws Exception {
        String v = Injector.runShell("settings get system " + key).trim();
        return "null".equals(v) ? "" : v;
    }

    private static void sysPut(String key, String value) throws Exception {
        if (value.isEmpty()) {
            Injector.runShell("settings delete system " + key);
        } else {
            Injector.runShell("settings put system " + key + " '" + value.replace("'", "") + "'");
        }
    }

    private static String addPkg(String list, String pkg) {
        if (list.isEmpty()) return pkg;
        for (String s : list.split(",")) if (s.trim().equals(pkg)) return list;
        return list + "," + pkg;
    }

    /** mode 1: 허용 목록 추가, 2: 오작동 방지 끄기, 0: 저장해 둔 원래 값으로 복원. */
    private void experiment(int mode) {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        android.content.SharedPreferences sp = getSharedPreferences("backup", MODE_PRIVATE);
        new Thread(() -> {
            StringBuilder log = new StringBuilder();
            try {
                if (!sp.getBoolean("saved", false)) {
                    android.content.SharedPreferences.Editor e = sp.edit();
                    for (String k : EXP_KEYS) e.putString(k, sysGet(k));
                    e.putBoolean("saved", true).apply();
                    log.append("원래 값 저장함\n");
                }
                String pkg = getPackageName();
                if (mode == 1) {
                    sysPut("app_whiteList", addPkg(sysGet("app_whiteList"), pkg));
                    sysPut("display_app_whiteList", addPkg(sysGet("display_app_whiteList"), pkg));
                } else if (mode == 2) {
                    sysPut("prevent_press_home_accidentally", "0");
                } else {
                    if (!sp.getBoolean("saved", false)) throw new Exception("저장된 원래 값 없음");
                    for (String k : EXP_KEYS) sysPut(k, sp.getString(k, ""));
                    sp.edit().clear().apply();
                    log.append("원래 값으로 복원함\n");
                }
                log.append("\n현재 값:\n");
                for (String k : EXP_KEYS) log.append(k).append(" = ").append(sysGet(k)).append('\n');
                log.append("\n홈 버튼을 눌러 동작을 확인하세요.");
            } catch (Throwable t) {
                Throwable c = t.getCause() != null ? t.getCause() : t;
                log.append("실패: ").append(c);
            }
            final String text = log.toString();
            runOnUiThread(() -> showText(mode == 0 ? "복원" : "실험" + mode, text));
        }).start();
    }

    private static final String DUMP_SCRIPT =
            "D=/sdcard/Download/home2guide_dump; rm -rf $D; mkdir -p $D\n"
            + "echo '== 홈 설정을 참조하는 파일 찾기'\n"
            + "for f in /system/framework/*.jar /system_ext/framework/*.jar "
            + "$(pm path com.odin.gameassistant | cut -d: -f2) "
            + "$(pm path com.odin.settings | cut -d: -f2) "
            + "$(pm path com.odin.mapping | cut -d: -f2); do\n"
            + "  [ -f \"$f\" ] && grep -l -a 'prevent_press_home' \"$f\" 2>/dev/null\n"
            + "done\n"
            + "echo '== 복사'\n"
            + "for p in com.odin.gameassistant com.odin.settings com.odin.mapping; do\n"
            + "  a=$(pm path $p | head -1 | cut -d: -f2); [ -n \"$a\" ] && cp \"$a\" $D/$p.apk\n"
            + "done\n"
            + "cp /system/framework/services.jar $D/ 2>/dev/null\n"
            + "ls /system/framework/oat/arm64/ 2>/dev/null | grep -i services | while read n; do "
            + "cp /system/framework/oat/arm64/$n $D/; done\n"
            + "echo '== 결과 (크기 KB)'; du -k $D/*\n";

    private static final String LOG_SCRIPT =
            "echo '== focus'; dumpsys input | grep -iE 'FocusedWindow|FocusedApplication|focusedWindow' | head -10\n"
            + "echo '== devices'; dumpsys input | grep -E '^    [0-9]+: |Identifier:|Sources:' | head -60\n"
            + "echo '== log'; logcat -d 2>/dev/null | grep -v 'avc:' | grep -v 'libddexec' "
            + "| grep -iE 'Session|PadBridge|PhysicalShortcut|HomeGuide|drawer|InputDispatcher|Input|key|guide|Steam|Home2Guide|droiddeck' "
            + "| tail -300\n";

    private static final String GA_PKG = "com.odin.gameassistant/";

    /** restore=false: 현재 접근성 목록을 저장하고 GameAssistant만 뺀다. restore=true: 저장해 둔 목록으로 복구. */
    private void toggleGameAssistant(boolean restore) {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        android.content.SharedPreferences sp = getSharedPreferences("backup", MODE_PRIVATE);
        new Thread(() -> {
            StringBuilder log = new StringBuilder();
            try {
                String cur = Injector.runShell("settings get secure enabled_accessibility_services").trim();
                if (!restore) {
                    if (!sp.contains("a11y_list")) sp.edit().putString("a11y_list", cur).apply();
                    StringBuilder next = new StringBuilder();
                    for (String c : cur.split(":")) {
                        if (c.isEmpty() || c.startsWith(GA_PKG)) continue;
                        if (next.length() > 0) next.append(':');
                        next.append(c);
                    }
                    Injector.runShell("settings put secure enabled_accessibility_services '" + next + "'");
                    log.append("GameAssistant 접근성을 껐습니다.\n");
                } else {
                    String saved = sp.getString("a11y_list", null);
                    if (saved == null || saved.isEmpty() || "null".equals(saved)) throw new Exception("저장된 원래 목록 없음");
                    Injector.runShell("settings put secure enabled_accessibility_services '" + saved + "'");
                    sp.edit().remove("a11y_list").apply();
                    log.append("원래 목록으로 되돌렸습니다.\n");
                }
                log.append("\n현재 목록:\n")
                        .append(Injector.runShell("settings get secure enabled_accessibility_services").trim());
            } catch (Throwable t) {
                Throwable c = t.getCause() != null ? t.getCause() : t;
                log.append("실패: ").append(c);
            }
            final String text = log.toString();
            runOnUiThread(() -> showText(restore ? "되돌리기" : "GameAssistant 끄기", text));
        }).start();
    }

    /** 시험 직전에 눌러서 이전 로그를 지운다. */
    private void clearLog() {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        new Thread(() -> {
            String msg;
            try {
                Injector.runShell("logcat -c");
                msg = "로그를 비웠습니다. 이제 DroidDeck에서 시험한 뒤 '로그 수집'을 누르세요.";
            } catch (Throwable t) {
                msg = "실패: " + t;
            }
            final String m = msg;
            runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
        }).start();
    }

    /** DroidDeck이 110을 어떻게 처리했는지 보기 위해 입력 장치 목록과 최근 로그를 모은다(읽기만 함). */
    private void collectLog() {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "로그 수집 중...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String out;
            try {
                out = Injector.runShell(LOG_SCRIPT);
            } catch (Throwable t) {
                Throwable c = t.getCause() != null ? t.getCause() : t;
                out = "실패: " + c;
            }
            final String text = out;
            runOnUiThread(() -> showText("로그", text));
        }).start();
    }

    /** 홈 키 처리 코드를 분석하기 위해 관련 파일을 Download로 복사한다(시스템은 변경하지 않음). */
    private void dumpFirmware() {
        if (!Injector.shizukuReady()) {
            Toast.makeText(this, "먼저 Shizuku를 시작하고 1번 권한을 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "복사 중... (수십 초 걸릴 수 있음)", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            String out;
            try {
                out = Injector.runShell(DUMP_SCRIPT);
            } catch (Throwable t) {
                Throwable c = t.getCause() != null ? t.getCause() : t;
                out = "실패: " + c;
            }
            final String text = out;
            runOnUiThread(() -> showText("파일 복사 결과", text));
        }).start();
    }

    private void showText(String title, String text) {
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextIsSelectable(true);
        tv.setTextSize(12);
        tv.setPadding(pad, pad, pad, pad);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(tv);
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton("복사", (d, w) -> {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText(title, text));
                    Toast.makeText(this, "복사됨", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("닫기", null)
                .show();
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
            int id = Injector.targetDevice(this, -1);
            Injector.noFallback = getSharedPreferences(Injector.PREFS, MODE_PRIVATE)
                    .getBoolean(Injector.KEY_NO_FALLBACK, true);
            long t = SystemClock.uptimeMillis();
            boolean ok = Injector.sendGuide(KeyEvent.ACTION_DOWN, t, id);
            SystemClock.sleep(80);
            ok &= Injector.sendGuide(KeyEvent.ACTION_UP, t, id);
            final boolean result = ok;
            runOnUiThread(() -> Toast.makeText(this,
                    result ? "전송 성공 · " + Injector.describeDevice(id) : "전송 실패",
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
        // 110을 이 화면이 직접 처리해서, 처리되지 않은 키의 대체(fallback) 동작이 일어나지 않게 한다.
        if (event.getKeyCode() == Injector.GUIDE_KEYCODE) return true;
        return super.dispatchKeyEvent(event);
    }
}
