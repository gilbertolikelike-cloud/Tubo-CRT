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

/** Painel de FPS + botoes: carga, camera (3a/1a/livre), colisao, personagem e pulo. */
final class HudOverlay {

    static final int[] LEVELS = {1, 4, 16};
    static volatile int copies = 1;

    private HudOverlay() {
    }

    private static void add(Activity a, Button b, int gravity, int left, int right) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, gravity);
        lp.leftMargin = left;
        lp.rightMargin = right;
        a.addContentView(b, lp);
    }

    static void attach(final Activity a, final FpsMeter meter, final Runnable onImport, final Runnable onDelete) {
        copies = 1;
        Player.firstPerson = false;
        Player.freeCam = false;
        Player.noclip = false;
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

        final Button load = new Button(a);
        load.setText("Carga: x1");
        load.setOnClickListener(v -> {
            int next = LEVELS[0];
            for (int i = 0; i < LEVELS.length; i++) {
                if (LEVELS[i] == copies) next = LEVELS[(i + 1) % LEVELS.length];
            }
            copies = next;
            meter.reset();
            load.setText("Carga: x" + next);
        });
        add(a, load, Gravity.BOTTOM | Gravity.START, 0, 0);

        final Button cam = new Button(a);
        cam.setText("Camera: 3a pessoa");
        cam.setOnClickListener(v -> {
            if (Player.freeCam) {
                Player.freeCam = false;
                Player.firstPerson = false;
                OrbitCam.I.pitch = 20f;
                cam.setText("Camera: 3a pessoa");
            } else if (Player.firstPerson) {
                Player.firstPerson = false;
                Player.freeCam = true;
                cam.setText("Camera: livre");
            } else {
                Player.firstPerson = true;
                OrbitCam.I.pitch = 0f;
                cam.setText("Camera: 1a pessoa");
            }
        });
        add(a, cam, Gravity.BOTTOM | Gravity.START, 330, 0);

        final Button col = new Button(a);
        col.setText("Colisao: ligada");
        col.setOnClickListener(v -> {
            boolean off = !Player.noclip;
            Player.noclip = off;
            col.setText(off ? "Colisao: desligada" : "Colisao: ligada");
        });
        add(a, col, Gravity.BOTTOM | Gravity.START, 760, 0);

        final Button who = new Button(a);
        who.setText("Personagem: " + Player.NAMES[Player.active]);
        who.setOnClickListener(v -> {
            Player.switchNext();
            who.setText("Personagem: " + Player.NAMES[Player.active]);
        });
        add(a, who, Gravity.BOTTOM | Gravity.START, 1190, 0);

        final Button jump = new Button(a);
        jump.setText("PULAR");
        jump.setTextSize(18f);
        jump.setOnClickListener(v -> Player.I.jump());
        add(a, jump, Gravity.BOTTOM | Gravity.END, 0, 300);

        final Button imp = new Button(a);
        imp.setText("Importar personagem");
        imp.setOnClickListener(v -> onImport.run());
        add(a, imp, Gravity.TOP | Gravity.END, 0, 20);

        final Button del = new Button(a);
        del.setText("Apagar este");
        del.setOnClickListener(v -> onDelete.run());
        add(a, del, Gravity.TOP | Gravity.END, 0, 560);

        final Handler h = new Handler(Looper.getMainLooper());
        h.post(new Runnable() {
            @Override public void run() {
                if (a.isFinishing() || a.isDestroyed()) return;
                tv.setText(meter.text());
                String[] nm = Player.NAMES;
                who.setText("Personagem: " + nm[Math.min(Player.active, nm.length - 1)]);
                h.postDelayed(this, 500);
            }
        });
    }
}
