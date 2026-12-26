package com.ibrahim.malafaty;

import android.app.Activity;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Password or fingerprint gate in front of the app. */
public class LockActivity extends Activity {

    private Theme th;
    private EditText input;
    private TextView error;
    private CancellationSignal cancel;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.current(this);
        Ui.edgeToEdge(this, th);

        FrameLayout root = new FrameLayout(this);
        BackgroundView bg = new BackgroundView(this);
        bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = Ui.column(this);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 28);
        page.setPadding(p, Ui.statusBarHeight(this) + Ui.dp(this, 40), p, p);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(Ui.round(this, th.accent, 26));
        LineIcon lock = new LineIcon(this).kind(LineIcon.LOCK).color(th.dark ? 0xFF08161F : 0xFFFFFFFF);
        iconBox.addView(lock, new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
        page.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 88), Ui.dp(this, 88)));
        page.addView(Ui.space(this, 1, Ui.dp(this, 16)));
        page.addView(Ui.text(this, S.t("lock_title"), 20f, th.text, true));
        page.addView(Ui.space(this, 1, Ui.dp(this, 6)));
        page.addView(Ui.text(this, S.t("lock_sub"), 12f, th.sub, false));
        page.addView(Ui.space(this, 1, Ui.dp(this, 20)));

        input = new EditText(this);
        input.setHint(S.t("password_enter"));
        input.setSingleLine(true);
        input.setGravity(Gravity.CENTER);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setTextColor(th.text);
        input.setHintTextColor(th.sub);
        input.setBackground(Ui.round(this, th.card, 14));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = Ui.dp(this, 4);
        page.addView(input, ip);

        error = Ui.text(this, "", 12f, 0xFFFF6B6B, false);
        page.addView(error);

        TextView go = Ui.text(this, S.t("lock_enter"), 15f, th.dark ? 0xFF08161F : 0xFFFFFFFF, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(Ui.round(this, th.accent, 16));
        Ui.addRipple(this, go, th, 16);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 50));
        gp.topMargin = Ui.dp(this, 14);
        page.addView(go, gp);
        go.setOnClickListener(v -> submit());

        TextView bio = Ui.text(this, S.t("lock_use_biometric"), 13f, th.accent, false);
        bio.setGravity(Gravity.CENTER);
        bio.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 8));
        bio.setVisibility("biometric".equals(Prefs.lockMode(this)) && Build.VERSION.SDK_INT >= 28 ? View.VISIBLE : View.GONE);
        page.addView(bio);
        bio.setOnClickListener(v -> biometric());

        setContentView(root);
        root.setLayoutDirection(Ui.dir());
        if ("biometric".equals(Prefs.lockMode(this)) && Build.VERSION.SDK_INT >= 28) {
            biometric();
        }
    }

    private void submit() {
        String pwd = input.getText().toString().trim();
        if (SettingsActivity.verifyPassword(this, pwd)) {
            unlock();
        } else {
            error.setText(S.t("password_wrong"));
            input.setText("");
        }
    }

    private void biometric() {
        if (Build.VERSION.SDK_INT < 28) return;
        try {
            cancel = new CancellationSignal();
            BiometricPrompt bp = new BiometricPrompt.Builder(this)
                    .setTitle(S.t("lock_title"))
                    .setNegativeButton(S.t("lock_enter"), getMainExecutor(), (d, w) -> { })
                    .build();
            bp.authenticate(cancel, getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) { unlock(); }
                @Override public void onAuthenticationError(int code, CharSequence msg) { }
            });
        } catch (Exception e) {
            Ui.toast(this, S.t("password_enter"));
        }
    }

    private void unlock() {
        App.unlocked = true;
        if (cancel != null) { try { cancel.cancel(); } catch (Exception ignored) { } }
        finish();
    }

    @Override
    public void onBackPressed() {
        // stay on the lock screen; leaving the app is handled by the system
        moveTaskToBack(true);
    }
}
