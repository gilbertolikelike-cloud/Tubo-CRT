package com.crtoverlay;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Texto com FPS no canto + botao "Carga" (desenha a cena 1x, 4x ou 16x) para esforcar o aparelho. */
final class HudOverlay {

    static final int[] LEVELS = {1, 4, 16};
    static volatile int copies = 1;

    private HudOverlay() {
    }

    static void attach(final Activity a, final FpsMeter meter) {
        copies = 1;
        Player.I.firstPerson = false;
        Player.I.noclip = false;
        OrbitCam.I.pitch = 20f;
        final TextView tv = new TextView(a);
        tv.setTextColor(0xFFFFFF66);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setBackgroundColor(0xAA000000);
        tv.setPadding(16, 10, 16, 10);
        a.addContentView(tv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START));

        final Button b = new Button(a);
        b.setText("Carga: x1");
        b.setOnClickListener(v -> {
            int next = LEVELS[0];
            for (int i = 0; i < LEVELS.length; i++) {
                if (LEVELS[i] == copies) next = LEVELS[(i + 1) % LEVELS.length];
            }
            copies = next;
            meter.reset();
            b.setText("Carga: x" + next);
        });
        a.addContentView(b, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START));

        final Button cam = new Button(a);
        cam.setText("Camera: 3a pessoa");
        cam.setOnClickListener(v -> {
            boolean fp = !Player.I.firstPerson;
            Player.I.firstPerson = fp;
            OrbitCam.I.pitch = fp ? 0f : 20f;
            cam.setText(fp ? "Camera: 1a pessoa" : "Camera: 3a pessoa");
        });
        FrameLayout.LayoutParams lc = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        lc.leftMargin = 330;
        a.addContentView(cam, lc);

        final Button col = new Button(a);
        col.setText("Colisao: ligada");
        col.setOnClickListener(v -> {
            boolean off = !Player.I.noclip;
            Player.I.noclip = off;
            col.setText(off ? "Colisao: desligada" : "Colisao: ligada");
        });
        FrameLayout.LayoutParams lcol = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        lcol.leftMargin = 760;
        a.addContentView(col, lcol);

        final Handler h = new Handler(Looper.getMainLooper());
        h.post(new Runnable() {
            @Override public void run() {
                if (a.isFinishing() || a.isDestroyed()) return;
                tv.setText(meter.text());
                h.postDelayed(this, 500);
            }
        });
    }
}
