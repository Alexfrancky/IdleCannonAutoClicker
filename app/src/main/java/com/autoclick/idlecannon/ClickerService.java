package com.autoclick.idlecannon;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Service d'accessibilité : prend une capture de l'écran toutes les ~0,4 s, repère les
 * power-ups / bonus d'Idle Cannon (voir {@link PickupDetector}) et les touche.
 * Un petit bouton flottant ON/OFF (déplaçable) permet de l'activer depuis le jeu.
 */
public class ClickerService extends AccessibilityService {

    private static final int WORK_WIDTH = 360;   // largeur visée pour l'analyse
    private static final int MAX_TAPS_PER_SCAN = 6;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Executor worker = Executors.newSingleThreadExecutor();

    private WindowManager wm;
    private TextView overlay;
    private GradientDrawable overlayBg;
    private WindowManager.LayoutParams overlayLp;

    private volatile boolean running = false;
    private int taps = 0;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createOverlay();
        refreshOverlay("");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Rien à faire : on s'appuie uniquement sur les captures d'écran.
    }

    @Override
    public void onInterrupt() {
        stopRunning();
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        stopRunning();
        removeOverlay();
        return super.onUnbind(intent);
    }

    // ------------------------------------------------------------------ ON / OFF

    private void toggle() {
        if (running) {
            stopRunning();
        } else {
            running = true;
            taps = 0;
            refreshOverlay("");
            main.removeCallbacks(scanRunnable);
            main.post(scanRunnable);
        }
    }

    private void stopRunning() {
        running = false;
        main.removeCallbacks(scanRunnable);
        refreshOverlay("");
    }

    // ------------------------------------------------------------------ Boucle de scan

    private final Runnable scanRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            if (!gameInForeground()) {
                refreshOverlay("pause");
                scheduleNext();
                return;
            }
            refreshOverlay("");
            try {
                takeScreenshot(Display.DEFAULT_DISPLAY, worker, new TakeScreenshotCallback() {
                    @Override
                    public void onSuccess(ScreenshotResult result) {
                        try {
                            handleScreenshot(result);
                        } catch (Throwable t) {
                            // On ignore cette image et on continue.
                        }
                        scheduleNext();
                    }

                    @Override
                    public void onFailure(int errorCode) {
                        scheduleNext();
                    }
                });
            } catch (Throwable t) {
                scheduleNext();
            }
        }
    };

    private void scheduleNext() {
        if (running) {
            main.postDelayed(scanRunnable, Prefs.interval(this));
        }
    }

    private boolean gameInForeground() {
        String want = Prefs.pkg(this);
        if (want.isEmpty()) {
            return true;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            return true; // état transitoire : on tolère
        }
        CharSequence pkg = root.getPackageName();
        return pkg == null || want.contentEquals(pkg);
    }

    // ------------------------------------------------------------------ Analyse + clics

    private void handleScreenshot(ScreenshotResult result) {
        HardwareBuffer buffer = result.getHardwareBuffer();
        Bitmap hw = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
        if (hw == null) {
            buffer.close();
            return;
        }
        Bitmap sw = hw.copy(Bitmap.Config.ARGB_8888, false);
        hw.recycle();
        buffer.close();
        if (sw == null) {
            return;
        }
        int w = sw.getWidth(), h = sw.getHeight();
        int[] pixels = new int[w * h];
        sw.getPixels(pixels, 0, w, 0, 0, w, h);
        sw.recycle();

        int k = Math.max(1, Math.round(w / (float) WORK_WIDTH));
        int[] small = PickupDetector.downscale(pixels, w, h, k);
        List<PickupDetector.Hit> hits =
                PickupDetector.detect(small, w / k, h / k, Prefs.enabledArray(this));
        if (hits.isEmpty()) {
            return;
        }
        final int n = Math.min(hits.size(), MAX_TAPS_PER_SCAN);
        final GestureDescription.Builder gb = new GestureDescription.Builder();
        for (int i = 0; i < n; i++) {
            PickupDetector.Hit hit = hits.get(i);
            Path p = new Path();
            p.moveTo(hit.x * w, hit.y * h);
            gb.addStroke(new GestureDescription.StrokeDescription(p, i * 90L, 40L));
        }
        main.post(new Runnable() {
            @Override
            public void run() {
                if (!running) {
                    return;
                }
                dispatchGesture(gb.build(), null, null);
                taps += n;
                refreshOverlay("");
            }
        });
    }

    // ------------------------------------------------------------------ Bouton flottant

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void createOverlay() {
        overlay = new TextView(this);
        overlay.setGravity(Gravity.CENTER);
        overlay.setTextColor(Color.WHITE);
        overlay.setTextSize(11f);
        overlayBg = new GradientDrawable();
        overlayBg.setShape(GradientDrawable.OVAL);
        overlay.setBackground(overlayBg);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int size = dp(54);
        overlayLp = new WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        overlayLp.gravity = Gravity.TOP | Gravity.START;
        overlayLp.x = dm.widthPixels - size - dp(6);
        overlayLp.y = Math.round(dm.heightPixels * 0.56f);

        overlay.setOnTouchListener(new android.view.View.OnTouchListener() {
            private float downX, downY;
            private int startX, startY;
            private boolean moved;

            @Override
            public boolean onTouch(android.view.View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = overlayLp.x;
                        startY = overlayLp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) {
                            moved = true;
                        }
                        if (moved) {
                            overlayLp.x = startX + Math.round(dx);
                            overlayLp.y = startY + Math.round(dy);
                            wm.updateViewLayout(overlay, overlayLp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            toggle();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        wm.addView(overlay, overlayLp);
    }

    private void refreshOverlay(final String note) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (overlay == null) {
                    return;
                }
                if (running) {
                    overlayBg.setColor(note.isEmpty() ? 0xCC1B9E4B : 0xCC8A6D00);
                    overlay.setText(note.isEmpty() ? "ON\n" + taps : "ON\n" + note);
                } else {
                    overlayBg.setColor(0xCCB3261E);
                    overlay.setText("OFF");
                }
            }
        });
    }

    private void removeOverlay() {
        if (overlay != null && wm != null) {
            try {
                wm.removeView(overlay);
            } catch (Throwable ignored) {
            }
            overlay = null;
        }
    }
}
