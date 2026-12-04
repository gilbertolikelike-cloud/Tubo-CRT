package com.crtoverlay;

import android.view.MotionEvent;
import android.view.View;

/**
 * Metade esquerda = joystick (onde o dedo desce); metade direita = girar a camera.
 * Dois dedos na metade direita (sem joystick) = pinca de zoom.
 */
final class GameInput implements View.OnTouchListener {

    static volatile float joyX = 0f, joyY = 0f;
    private static final float RADIUS = 160f;

    private int joyId = -1, lookId = -1;
    private float joyOx, joyOy, lookX, lookY, lastPinch = 0f;

    @Override public boolean onTouch(View v, MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            lastPinch = 0f;
            int i = e.getActionIndex();
            int id = e.getPointerId(i);
            float x = e.getX(i), y = e.getY(i);
            if (x < v.getWidth() / 2f) {
                if (joyId < 0) {
                    joyId = id;
                    joyOx = x;
                    joyOy = y;
                    joyX = 0f;
                    joyY = 0f;
                }
            } else if (lookId < 0) {
                lookId = id;
                lookX = x;
                lookY = y;
            }
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (e.getPointerCount() >= 2 && joyId < 0) {
                float dx = e.getX(0) - e.getX(1), dy = e.getY(0) - e.getY(1);
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (lastPinch > 0f && d > 1f) OrbitCam.I.zoom(d / lastPinch);
                lastPinch = d;
                return true;
            }
            lastPinch = 0f;
            for (int i = 0; i < e.getPointerCount(); i++) {
                int id = e.getPointerId(i);
                if (id == joyId) {
                    float dx = (e.getX(i) - joyOx) / RADIUS;
                    float dy = (joyOy - e.getY(i)) / RADIUS;
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    if (len > 1f) {
                        dx /= len;
                        dy /= len;
                    }
                    joyX = dx;
                    joyY = dy;
                } else if (id == lookId) {
                    OrbitCam.I.look(e.getX(i) - lookX, e.getY(i) - lookY);
                    lookX = e.getX(i);
                    lookY = e.getY(i);
                }
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            joyId = -1;
            lookId = -1;
            joyX = 0f;
            joyY = 0f;
            lastPinch = 0f;
        } else if (a == MotionEvent.ACTION_POINTER_UP) {
            lastPinch = 0f;
            int id = e.getPointerId(e.getActionIndex());
            if (id == joyId) {
                joyId = -1;
                joyX = 0f;
                joyY = 0f;
            } else if (id == lookId) {
                lookId = -1;
            }
        }
        return true;
    }
}
