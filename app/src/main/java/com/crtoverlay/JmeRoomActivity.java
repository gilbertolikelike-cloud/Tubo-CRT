package com.crtoverlay;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;

import com.jme3.app.AndroidHarness;

/**
 * QUARTO 3D - versao jMonkeyEngine (3.9.0-stable).
 * O AndroidHarness cria a tela e instancia a classe JmeRoomApp pelo nome.
 * Toque e HUD de FPS sao os mesmos da versao nossa, para o teste ser justo.
 */
public class JmeRoomActivity extends AndroidHarness {

    static volatile Activity current;
    static final FpsMeter METER = new FpsMeter();

    private OrbitCam.Touch orbit;

    public JmeRoomActivity() {
        appClass = "com.crtoverlay.JmeRoomApp";
    }

    @Override public void onCreate(Bundle savedInstanceState) {
        current = this;
        orbit = new OrbitCam.Touch(this);
        super.onCreate(savedInstanceState);
        // o painel de FPS entra um instante depois, quando a tela do jMonkey ja abriu
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!isFinishing()) HudOverlay.attach(this, METER);
        }, 800);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        if (orbit != null) orbit.handle(ev);
        return super.dispatchTouchEvent(ev);
    }
}
