package com.crtoverlay;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Personagens controlaveis. Todos ficam no quarto ao mesmo tempo (como no GTA): voce controla um,
 * os outros ficam parados onde foram deixados. O botao "Personagem" troca; a camera desliza.
 */
final class Player {

    static volatile Player[] ALL = {new Player(), new Player()};
    static volatile String[] NAMES = {"Homem", "Fernanda"};
    static volatile String[] FILES = {null, null};   // arquivo dos personagens importados (null = de fabrica)
    static volatile int active = 0;
    static volatile Player I = ALL[0];
    static float spawnX = 0f, spawnZ = -24f;
    private static final Map<String, Player> BY_NAME = new HashMap<>();

    static volatile float switchT = 0f;        // 1 -> 0 durante a troca de personagem
    static volatile boolean firstPerson = false;
    static volatile boolean freeCam = false;
    static volatile boolean noclip = false;

    float x = 0f, y = 0f, z = -24f, vy = 0f;
    float heading = 0f;   // graus; 0 = olhando para +Z
    float phase = 0f;     // balanco procedural (personagem sem animacao)
    float animT = 0f;     // relogio da animacao ao andar
    float walk = 0f;      // 0 parado .. 1 andando
    boolean running = false;
    float vx = 0f, vz = 0f;   // velocidade no mundo (unidades/s), usada pela fisica de mola do cabelo
    float clock = 0f;     // relogio livre (animacao escolhida / idle)
    float airT = 0f;      // tempo no ar
    int animSel = -1;     // -1 = automatico; >=0 = animacao escolhida no botao
    String[] anims = new String[0];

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
            spawnX = (float) sp.getDouble(0);
            spawnZ = (float) sp.getDouble(1);
            ALL[0].x = spawnX;
            ALL[0].z = spawnZ;
            ALL[1].x = spawnX + 8f;
            ALL[1].z = spawnZ;
        } catch (Exception e) {
            Log.e("Player", "colisoes.json", e);
        }
    }

    /** Define a lista de personagens (de fabrica + importados). Quem ja existia mantem a posicao. */
    static void setRoster(String[] names, String[] files) {
        if (BY_NAME.isEmpty()) {
            BY_NAME.put("Homem", ALL[0]);
            BY_NAME.put("Fernanda", ALL[1]);
        }
        Player cur = I;
        Player[] arr = new Player[names.length];
        for (int i = 0; i < arr.length; i++) {
            Player p = BY_NAME.get(names[i]);
            if (p == null) {
                p = new Player();
                p.x = spawnX + 20f * (i % 4);
                p.z = spawnZ + 20f * (i / 4);
                BY_NAME.put(names[i], p);
            }
            arr[i] = p;
        }
        NAMES = names;
        FILES = files;
        ALL = arr;
        int idx = 0;
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == cur) idx = i;
        }
        active = idx;
        I = ALL[idx];
    }

    /** Troca o personagem controlado (GTA, mas com camera que desliza). */
    static void switchNext() {
        int n = ALL.length;
        if (n < 2) return;
        active = (active + 1) % n;
        I = ALL[active];
        switchT = 1f;
    }

    void setAnims(String[] names) {
        anims = names;
        if (animSel >= names.length) animSel = -1;
    }

    /** auto -> animacao 1 -> animacao 2 ... -> auto */
    void nextAnim() {
        if (anims.length == 0) return;
        animSel = animSel + 1 >= anims.length ? -1 : animSel + 1;
        clock = 0f;
    }

    String animLabel() {
        if (anims.length == 0) return "nenhuma";
        return animSel < 0 ? "auto" : anims[animSel];
    }

    void jump() {
        if (y <= 0.01f && !freeCam) vy = 62f;
    }

    /** jx: direita(+); jy: frente(+); camYaw: direcao da camera; isActive: e o personagem controlado. */
    void update(float dt, float jx, float jy, float camYaw, boolean isActive) {
        clock += dt;
        y += vy * dt;
        vy -= 190f * dt;
        if (y < 0f) {
            y = 0f;
            vy = 0f;
        }
        if (y > 0.01f) airT += dt;
        else airT = 0f;
        final float px0 = x, pz0 = z;
        float len = (float) Math.sqrt(jx * jx + jy * jy);
        running = false;
        if (len > 0.12f) {
            double yw = Math.toRadians(camYaw);
            float fx = (float) -Math.sin(yw), fz = (float) -Math.cos(yw);
            float rx = (float) Math.cos(yw), rz = (float) -Math.sin(yw);
            float mx = fx * jy + rx * jx, mz = fz * jy + rz * jx;
            float ml = (float) Math.sqrt(mx * mx + mz * mz);
            if (ml > 1e-4f) {
                mx /= ml;
                mz /= ml;
                running = len > 0.9f;
                float sp = SPEED * Math.min(len, 1f) * (running ? 1.6f : 1f) * dt;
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
                animT += dt * Math.max(len, 0.5f) * (running ? 1.7f : 1f);
            }
            walk = Math.min(1f, walk + dt * 6f);
            phase += dt * 10f * Math.min(len, 1f);
        } else {
            walk = Math.max(0f, walk - dt * 6f);
        }
        if (dt > 1e-4f) {
            vx = (x - px0) / dt;
            vz = (z - pz0) / dt;
        }
        if (firstPerson && isActive) heading = camYaw + 180f;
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
