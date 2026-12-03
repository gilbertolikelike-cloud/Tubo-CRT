package com.crtoverlay;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Boneco controlavel (protótipo): posicao, direcao, animacao de andar e colisao simples. */
final class Player {

    static final Player I = new Player();

    volatile boolean firstPerson = false;
    volatile boolean noclip = false;   // atravessa tudo (para testes)
    float x = 0f, z = -24f;
    float heading = 0f;   // graus; 0 = olhando para +Z
    float phase = 0f;
    float walk = 0f;      // 0 parado .. 1 andando

    private static final float SPEED = 26f;
    private static final float R = 1.5f;   // raio do boneco

    // colisoes geradas dos moveis do quarto (assets/colisoes.json): paredes do piso + caixas
    static volatile float[] bounds = {-35f, -26f, 35f, 29f};
    static volatile float[][] boxes = new float[0][];

    static void load(Context ctx) {
        try {
            InputStream in = ctx.getAssets().open("colisoes.json");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(new String(out.toByteArray(), "UTF-8"));
            JSONArray b = o.getJSONArray("bounds");
            bounds = new float[]{(float) b.getDouble(0), (float) b.getDouble(1),
                    (float) b.getDouble(2), (float) b.getDouble(3)};
            JSONArray bx = o.getJSONArray("boxes");
            float[][] arr = new float[bx.length()][4];
            for (int i = 0; i < arr.length; i++) {
                JSONArray q = bx.getJSONArray(i);
                for (int k = 0; k < 4; k++) arr[i][k] = (float) q.getDouble(k);
            }
            boxes = arr;
            JSONArray sp = o.getJSONArray("spawn");
            I.x = (float) sp.getDouble(0);
            I.z = (float) sp.getDouble(1);
        } catch (Exception e) {
            Log.e("Player", "colisoes.json", e);
        }
    }

    /** jx: direita(+); jy: frente(+); camYaw: direcao da camera. */
    void update(float dt, float jx, float jy, float camYaw) {
        float len = (float) Math.sqrt(jx * jx + jy * jy);
        if (len > 0.12f) {
            double y = Math.toRadians(camYaw);
            float fx = (float) -Math.sin(y), fz = (float) -Math.cos(y);
            float rx = (float) Math.cos(y), rz = (float) -Math.sin(y);
            float mx = fx * jy + rx * jx, mz = fz * jy + rz * jx;
            float ml = (float) Math.sqrt(mx * mx + mz * mz);
            if (ml > 1e-4f) {
                mx /= ml;
                mz /= ml;
                float sp = SPEED * Math.min(len, 1f) * dt;
                move(mx * sp, 0f);
                move(0f, mz * sp);
                if (!firstPerson) {
                    float target = (float) Math.toDegrees(Math.atan2(mx, mz));
                    float diff = ((target - heading + 540f) % 360f) - 180f;
                    float step = 720f * dt;
                    if (diff > step) diff = step;
                    if (diff < -step) diff = -step;
                    heading += diff;
                }
            }
            walk = Math.min(1f, walk + dt * 6f);
            phase += dt * 10f * Math.min(len, 1f);
        } else {
            walk = Math.max(0f, walk - dt * 6f);
        }
        if (firstPerson) heading = camYaw + 180f;
    }

    private void move(float dx, float dz) {
        float nx = x + dx, nz = z + dz;
        if (noclip || !blocked(nx, nz)) {
            x = nx;
            z = nz;
        }
    }

    private static boolean blocked(float px, float pz) {
        float[] bd = bounds;
        if (px < bd[0] + R || px > bd[2] - R || pz < bd[1] + R || pz > bd[3] - R) return true;
        for (float[] b : boxes) {
            if (px > b[0] - R && px < b[2] + R && pz > b[1] - R && pz < b[3] + R) return true;
        }
        return false;
    }
}
