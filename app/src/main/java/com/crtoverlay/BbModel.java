package com.crtoverlay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * Leitor de arquivos .bbmodel do Blockbench (formato livre, versao 5.0).
 * Le cubos e malhas (mesh), as texturas embutidas (base64) e monta listas de triangulos
 * agrupadas por textura. Ainda NAO le rotacao, origem de grupo nem animacao
 * (a mesa nao usa; isso entra quando o NPC chegar).
 */
final class BbModel {

    /** Triangulos de uma textura: 8 floats por vertice (x, y, z, nx, ny, nz, u, v). */
    static final class Batch {
        int texture;
        float[] data = new float[8 * 2048];
        int floats = 0;

        int vertexCount() { return floats / 8; }

        void add(float[] p, float[] n, float u, float v) {
            if (floats + 8 > data.length) data = Arrays.copyOf(data, data.length * 2);
            data[floats++] = p[0];
            data[floats++] = p[1];
            data[floats++] = p[2];
            data[floats++] = n[0];
            data[floats++] = n[1];
            data[floats++] = n[2];
            data[floats++] = u;
            data[floats++] = v;
        }
    }

    final List<Bitmap> textures = new ArrayList<>();
    final List<Batch> batches = new ArrayList<>();
    int triangleCount = 0;
    float minX = 1e9f, minY = 1e9f, minZ = 1e9f;
    float maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;

    private final List<double[]> texUv = new ArrayList<>();
    private Batch[] byTex;

    static BbModel load(Context ctx, String asset) throws Exception {
        BbModel m = new BbModel();
        JSONObject root = new JSONObject(readAsset(ctx, asset));

        double resW = 64, resH = 64;
        JSONObject res = root.optJSONObject("resolution");
        if (res != null) {
            resW = num(res, "width", 64);
            resH = num(res, "height", 64);
        }

        JSONArray texs = root.optJSONArray("textures");
        int nTex = texs == null ? 0 : texs.length();
        for (int i = 0; i < nTex; i++) {
            JSONObject t = texs.getJSONObject(i);
            String src = t.optString("source", "");
            int comma = src.indexOf(',');
            byte[] bytes = Base64.decode(src.substring(comma + 1), Base64.DEFAULT);
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp == null) throw new Exception("textura " + i + " invalida");
            m.textures.add(bmp);
            m.texUv.add(new double[]{num(t, "uv_width", resW), num(t, "uv_height", resH)});
        }
        if (nTex == 0) throw new Exception("o arquivo nao tem textura");
        m.byTex = new Batch[nTex];

        JSONArray els = root.getJSONArray("elements");
        for (int i = 0; i < els.length(); i++) {
            JSONObject e = els.getJSONObject(i);
            if (!e.optBoolean("visibility", true)) continue;
            String type = e.optString("type", "cube");
            if (type.equals("mesh")) m.addMesh(e);
            else if (type.equals("cube")) m.addCube(e);
        }

        for (int i = 0; i < nTex; i++) {
            if (m.byTex[i] != null) {
                m.byTex[i].texture = i;
                m.batches.add(m.byTex[i]);
            }
        }
        if (m.triangleCount == 0) throw new Exception("nenhuma peca encontrada");
        return m;
    }

    // ------------------------------------------------------------------
    private Batch batchFor(int tex) {
        if (tex < 0 || tex >= byTex.length) tex = 0;
        if (byTex[tex] == null) byTex[tex] = new Batch();
        return byTex[tex];
    }

    private void addMesh(JSONObject e) throws Exception {
        double[] o = arr3(e.optJSONArray("origin"));
        JSONObject verts = e.getJSONObject("vertices");
        JSONObject faces = e.getJSONObject("faces");

        Iterator<String> it = faces.keys();
        while (it.hasNext()) {
            JSONObject f = faces.getJSONObject(it.next());
            JSONArray fv = f.getJSONArray("vertices");
            int n = fv.length();
            if (n < 3) continue;
            int tex = f.optInt("texture", 0);
            if (tex < 0 || tex >= texUv.size()) tex = 0;
            double uw = texUv.get(tex)[0], uh = texUv.get(tex)[1];
            JSONObject uv = f.optJSONObject("uv");

            float[][] p = new float[n][3];
            float[][] t = new float[n][2];
            for (int k = 0; k < n; k++) {
                String id = fv.getString(k);
                JSONArray v = verts.getJSONArray(id);
                p[k][0] = (float) (o[0] + v.getDouble(0));
                p[k][1] = (float) (o[1] + v.getDouble(1));
                p[k][2] = (float) (o[2] + v.getDouble(2));
                JSONArray tv = uv == null ? null : uv.optJSONArray(id);
                if (tv != null) {
                    t[k][0] = (float) (tv.getDouble(0) / uw);
                    t[k][1] = (float) (tv.getDouble(1) / uh);
                }
                grow(p[k]);
            }
            float[] nor = newell(p);
            Batch b = batchFor(tex);
            for (int k = 1; k < n - 1; k++) {
                b.add(p[0], nor, t[0][0], t[0][1]);
                b.add(p[k], nor, t[k][0], t[k][1]);
                b.add(p[k + 1], nor, t[k + 1][0], t[k + 1][1]);
                triangleCount++;
            }
        }
    }

    private void addCube(JSONObject e) throws Exception {
        JSONArray fr = e.getJSONArray("from");
        JSONArray to = e.getJSONArray("to");
        float fx = (float) fr.getDouble(0), fy = (float) fr.getDouble(1), fz = (float) fr.getDouble(2);
        float tx = (float) to.getDouble(0), ty = (float) to.getDouble(1), tz = (float) to.getDouble(2);
        JSONObject faces = e.getJSONObject("faces");

        String[] names = {"north", "south", "east", "west", "up", "down"};
        // cada face: cantos na ordem topo-esquerda, topo-direita, baixo-esquerda, baixo-direita
        float[][][] corners = {
                {{tx, ty, fz}, {fx, ty, fz}, {tx, fy, fz}, {fx, fy, fz}},   // north
                {{fx, ty, tz}, {tx, ty, tz}, {fx, fy, tz}, {tx, fy, tz}},   // south
                {{tx, ty, tz}, {tx, ty, fz}, {tx, fy, tz}, {tx, fy, fz}},   // east
                {{fx, ty, fz}, {fx, ty, tz}, {fx, fy, fz}, {fx, fy, tz}},   // west
                {{fx, ty, fz}, {tx, ty, fz}, {fx, ty, tz}, {tx, ty, tz}},   // up
                {{fx, fy, tz}, {tx, fy, tz}, {fx, fy, fz}, {tx, fy, fz}}    // down
        };

        for (int s = 0; s < 6; s++) {
            JSONObject f = faces.optJSONObject(names[s]);
            if (f == null) continue;
            int tex = f.optInt("texture", 0);
            if (tex < 0 || tex >= texUv.size()) tex = 0;
            double uw = texUv.get(tex)[0], uh = texUv.get(tex)[1];
            JSONArray uv = f.optJSONArray("uv");
            double u1 = 0, v1 = 0, u2 = 16, v2 = 16;
            if (uv != null && uv.length() >= 4) {
                u1 = uv.getDouble(0);
                v1 = uv.getDouble(1);
                u2 = uv.getDouble(2);
                v2 = uv.getDouble(3);
            }
            float a1 = (float) (u1 / uw), b1 = (float) (v1 / uh);
            float a2 = (float) (u2 / uw), b2 = (float) (v2 / uh);
            float[][] c = corners[s];
            float[][] t = {{a1, b1}, {a2, b1}, {a1, b2}, {a2, b2}};
            for (int k = 0; k < 4; k++) grow(c[k]);
            float[] nor = normal(c[0], c[2], c[3]);
            Batch b = batchFor(tex);
            // (topo-esq, baixo-esq, baixo-dir) e (topo-esq, baixo-dir, topo-dir)
            b.add(c[0], nor, t[0][0], t[0][1]);
            b.add(c[2], nor, t[2][0], t[2][1]);
            b.add(c[3], nor, t[3][0], t[3][1]);
            b.add(c[0], nor, t[0][0], t[0][1]);
            b.add(c[3], nor, t[3][0], t[3][1]);
            b.add(c[1], nor, t[1][0], t[1][1]);
            triangleCount += 2;
        }
    }

    // ------------------------------------------------------------------
    private void grow(float[] p) {
        if (p[0] < minX) minX = p[0];
        if (p[1] < minY) minY = p[1];
        if (p[2] < minZ) minZ = p[2];
        if (p[0] > maxX) maxX = p[0];
        if (p[1] > maxY) maxY = p[1];
        if (p[2] > maxZ) maxZ = p[2];
    }

    private static float[] normal(float[] a, float[] b, float[] c) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6f) return new float[]{0f, 1f, 0f};
        return new float[]{nx / len, ny / len, nz / len};
    }

    /** Normal de um poligono inteiro (metodo de Newell): nao falha se 3 vertices ficarem em linha. */
    private static float[] newell(float[][] p) {
        float nx = 0f, ny = 0f, nz = 0f;
        int n = p.length;
        for (int i = 0; i < n; i++) {
            float[] a = p[i];
            float[] b = p[(i + 1) % n];
            nx += (a[1] - b[1]) * (a[2] + b[2]);
            ny += (a[2] - b[2]) * (a[0] + b[0]);
            nz += (a[0] - b[0]) * (a[1] + b[1]);
        }
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6f) return new float[]{0f, 1f, 0f};
        return new float[]{nx / len, ny / len, nz / len};
    }

    private static double[] arr3(JSONArray a) throws Exception {
        if (a == null || a.length() < 3) return new double[]{0, 0, 0};
        return new double[]{a.getDouble(0), a.getDouble(1), a.getDouble(2)};
    }

    /** Le numero mesmo que o Blockbench tenha gravado como texto ("64"). */
    private static double num(JSONObject o, String key, double def) {
        Object v = o.opt(key);
        if (v == null) return def;
        try {
            double d = Double.parseDouble(String.valueOf(v));
            return d > 0 ? d : def;
        } catch (Exception ex) {
            return def;
        }
    }

    private static String readAsset(Context ctx, String name) throws Exception {
        InputStream in = ctx.getAssets().open(name);
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }
}
