package com.crtoverlay;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

/**
 * Camera orbital compartilhada pelos dois renderizadores.
 * A camera fica do lado de FORA do quarto (a frente dele e aberta), olhando para o centro.
 */
final class OrbitCam {

    static final OrbitCam I = new OrbitCam();

    // yaw 180 = camera do lado -Z olhando para a janela dos fundos
    volatile float yaw = 180f;
    volatile float pitch = 20f;
    volatile float dist = 55f;
    final float tx = 0f, ty = 16f, tz = 6f;

    static final float FOV = 45f, NEAR = 2f, FAR = 700f;
    volatile float fov = 45f;   // zoom da 1a pessoa / camera livre

    void eye(float[] out) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        out[0] = tx + dist * (float) (Math.sin(y) * Math.cos(p));
        out[1] = ty + dist * (float) Math.sin(p);
        out[2] = tz + dist * (float) (Math.cos(y) * Math.cos(p));
    }

    /** Girar a camera do jogo (3a ou 1a pessoa). */
    void look(float dx, float dy) {
        yaw -= dx * 0.2f;
        float np = pitch + dy * 0.2f;
        if (np < -50f) np = -50f;
        if (np > 60f) np = 60f;
        pitch = np;
    }

    void drag(float dx, float dy) {
        float ny = yaw - dx * 0.12f;
        float np = pitch + dy * 0.12f;
        if (ny < 100f) ny = 100f;
        if (ny > 260f) ny = 260f;
        if (np < 2f) np = 2f;
        if (np > 55f) np = 55f;
        yaw = ny;
        pitch = np;
    }

    /** factor > 1 aproxima. 3a pessoa: distancia; 1a pessoa e camera livre: FOV. */
    void zoom(float factor) {
        if (Player.firstPerson || Player.freeCam) {
            float nf = fov / factor;
            if (nf < 12f) nf = 12f;
            if (nf > 85f) nf = 85f;
            fov = nf;
        } else {
            float nd = dist / factor;
            if (nd < 6f) nd = 6f;
            if (nd > 170f) nd = 170f;
            dist = nd;
        }
    }

    /** Toque: um dedo gira, pinca aproxima/afasta. */
    static final class Touch {
        private final ScaleGestureDetector scaler;
        private float lastX, lastY;

        Touch(Context c) {
            scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    I.zoom(d.getScaleFactor());
                    return true;
                }
            });
        }

        boolean handle(MotionEvent e) {
            scaler.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getX();
                    lastY = e.getY();
                    break;
                case MotionEvent.ACTION_POINTER_UP: {
                    int keep = e.getActionIndex() == 0 ? 1 : 0;
                    lastX = e.getX(keep);
                    lastY = e.getY(keep);
                    break;
                }
                case MotionEvent.ACTION_MOVE:
                    if (e.getPointerCount() == 1 && !scaler.isInProgress()) {
                        I.drag(e.getX() - lastX, e.getY() - lastY);
                        lastX = e.getX();
                        lastY = e.getY();
                    }
                    break;
                default:
                    break;
            }
            return true;
        }
    }
}
