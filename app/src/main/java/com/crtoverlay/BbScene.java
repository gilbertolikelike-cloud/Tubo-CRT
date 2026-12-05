package com.crtoverlay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.Matrix;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Cena do Blockbench (.bbmodel, formato livre) com grupos (ossos) e animacao.
 * Usada IGUAL pelos dois renderizadores (o nosso em OpenGL ES e o do jMonkeyEngine),
 * para o teste de FPS ser justo.
 *
 * - Pecas fora de grupos animados vao para lotes ESTATICOS (um por textura).
 * - Cada grupo animado (e tudo que esta dentro dele) tem lotes proprios, desenhados com
 *   a matriz do grupo: M = T(origem + posicao) * Rz * Ry * Rx * S * T(-origem).
 * - Os vertices ficam em coordenadas absolutas do modelo (como no Blockbench).
 */
final class BbScene {

    /** Se a animacao sair espelhada no aparelho, e so mexer nestes sinais. */
    // Teste do Gilberto no aparelho: sinais + funcionam (os sinais -,-,+ deixavam a animacao errada)
    static final float[] ROT_SIGN = {1f, 1f, 1f};
    static volatile boolean xyzOrder = false;
    static volatile int preset = 1;
    static volatile float overlayClock = 0f;   // relogio das animacoes em camada (piscar, balanco...)
    static final String[] PRESET_NAMES = {"padrao", "sinais +", "ordem XYZ", "XYZ + sinais +"};

    /** Botao "Eixos" do jogo: testa outras convencoes de rotacao sem precisar de nova build. */
    static void nextPreset() {
        preset = (preset + 1) % 4;
        boolean plus = preset == 1 || preset == 3;
        ROT_SIGN[0] = plus ? 1f : -1f;
        ROT_SIGN[1] = plus ? 1f : -1f;
        ROT_SIGN[2] = 1f;
        POS_SIGN[0] = plus ? 1f : -1f;
        xyzOrder = preset >= 2;
    }

    /** Aplica a rotacao (graus) na ordem escolhida (padrao do Blockbench: Z, depois Y, depois X). */
    static void rotate(float[] m, float rx, float ry, float rz) {
        if (xyzOrder) {
            Matrix.rotateM(m, 0, rx, 1f, 0f, 0f);
            Matrix.rotateM(m, 0, ry, 0f, 1f, 0f);
            Matrix.rotateM(m, 0, rz, 0f, 0f, 1f);
        } else {
            Matrix.rotateM(m, 0, rz, 0f, 0f, 1f);
            Matrix.rotateM(m, 0, ry, 0f, 1f, 0f);
            Matrix.rotateM(m, 0, rx, 1f, 0f, 0f);
        }
    }
    static final float[] POS_SIGN = {1f, 1f, 1f};

    /** Triangulos de uma textura: 8 floats por vertice (x, y, z, nx, ny, nz, u, v). */
    static final class Batch {
        int texture;
        float[] data = new float[8 * 1024];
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

    /** Uma curva de keyframes (3 valores por ponto). */
    static final class Channel {
        final int n;
        final float[] t;
        final float[][] v;
        final boolean[] smooth;

        Channel(int n) {
            this.n = n;
            this.t = new float[n];
            this.v = new float[n][3];
            this.smooth = new boolean[n];
        }

        void eval(float time, float[] out) {
            if (n == 1 || time <= t[0]) {
                out[0] = v[0][0];
                out[1] = v[0][1];
                out[2] = v[0][2];
                return;
            }
            if (time >= t[n - 1]) {
                out[0] = v[n - 1][0];
                out[1] = v[n - 1][1];
                out[2] = v[n - 1][2];
                return;
            }
            int lo = 0, hi = n - 1;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (t[mid] <= time) lo = mid;
                else hi = mid;
            }
            float span = t[lo + 1] - t[lo];
            float u = span > 1e-6f ? (time - t[lo]) / span : 0f;
            float[] p1 = v[lo];
            float[] p2 = v[lo + 1];
            if (smooth[lo]) {
                float[] p0 = v[Math.max(lo - 1, 0)];
                float[] p3 = v[Math.min(lo + 2, n - 1)];
                for (int k = 0; k < 3; k++) {
                    out[k] = 0.5f * ((2f * p1[k])
                            + (-p0[k] + p2[k]) * u
                            + (2f * p0[k] - 5f * p1[k] + 4f * p2[k] - p3[k]) * u * u
                            + (-p0[k] + 3f * p1[k] - 3f * p2[k] + p3[k]) * u * u * u);
                }
            } else {
                for (int k = 0; k < 3; k++) out[k] = p1[k] + (p2[k] - p1[k]) * u;
            }
        }
    }

    /** Um grupo (osso) do Blockbench. */
    static final class Group {
        String name = "?";
        String uuid = "";
        float gx, gy, gz;        // rotacao base do grupo no Blockbench (graus)
        boolean hasBase;
        Channel orot, opos, oscl;   // animacao em CAMADA (toca sempre, por cima da principal)
        float olen = 1f;
        boolean hasOverlay;
        float sx, sz;               // rotacao da fisica de mola (graus)
        boolean spring;
        int index;
        Group parent;
        float ox, oy, oz;
        boolean animated;    // tem keyframes
        boolean dynamic;     // animado ou dentro de um animado (tem lotes proprios)
        boolean needsEval;   // precisa de matriz (dinamico ou ancestral de dinamico)
        Channel rot, pos, scl;
        Batch[] batches;     // por textura; so existe se dynamic
        private final float[] tmp = new float[3];

        /** Pose no instante 'time' ja com os sinais do Blockbench aplicados. */
        void pose(float time, float[] r, float[] p, float[] s) {
            r[0] = r[1] = r[2] = 0f;
            p[0] = p[1] = p[2] = 0f;
            s[0] = s[1] = s[2] = 1f;
            if (rot != null) {
                rot.eval(time, tmp);
                for (int k = 0; k < 3; k++) r[k] = tmp[k] * ROT_SIGN[k];
            }
            if (pos != null) {
                pos.eval(time, tmp);
                for (int k = 0; k < 3; k++) p[k] = tmp[k] * POS_SIGN[k];
            }
            if (scl != null) {
                scl.eval(time, tmp);
                s[0] = tmp[0];
                s[1] = tmp[1];
                s[2] = tmp[2];
            }
            if (hasBase) {
                r[0] += gx * ROT_SIGN[0];
                r[1] += gy * ROT_SIGN[1];
                r[2] += gz * ROT_SIGN[2];
            }
            if (hasOverlay) {
                float ot = olen > 0.01f ? overlayClock % olen : 0f;
                if (orot != null) {
                    orot.eval(ot, tmp);
                    for (int k = 0; k < 3; k++) r[k] += tmp[k] * ROT_SIGN[k];
                }
                if (opos != null) {
                    opos.eval(ot, tmp);
                    for (int k = 0; k < 3; k++) p[k] += tmp[k] * POS_SIGN[k];
                }
                if (oscl != null) {
                    oscl.eval(ot, tmp);
                    s[0] *= tmp[0];
                    s[1] *= tmp[1];
                    s[2] *= tmp[2];
                }
            }
            if (spring) {
                r[0] += sx;
                r[2] += sz;
            }
        }
    }

    final List<Bitmap> textures = new ArrayList<>();
    final List<Group> groups = new ArrayList<>();      // pais sempre antes dos filhos
    final List<Batch> staticBatches = new ArrayList<>();
    float length = 8f;
    final List<String> animNames = new ArrayList<>();
    private final List<Float> animLens = new ArrayList<>();
    private final List<Map<String, JSONObject>> animSets = new ArrayList<>();
    int defaultAnim = 0;
    int triangleCount = 0;
    float minX = 1e9f, minY = 1e9f, minZ = 1e9f;
    float maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;

    private final List<double[]> texUv = new ArrayList<>();
    private Batch[] staticByTex;
    private boolean forceDynamic = false;
    private float offX = 0f, offY = 0f, offZ = 0f;
    private final java.util.Set<String> skipTop = new java.util.HashSet<>();
    // pecas da mesa antiga que no Quarto_Realista estao deslocadas: sao trocadas pela Mesa_Cena_Leitura (append)
    private static final String[] ROOM_SKIP_TOP = {"Tampo", "Estrutura", "Pernas", "Livros", "Livro principal",
            "Luminária articulada", "Copo de lápis", "Objetos de mesa", "Cadeira_Escritorio",
            "Pagina_virando", "Ventilador_Mesa", "Lixeira_Mesa"};
    private final Map<String, JSONObject> elMap = new HashMap<>();
    private final Map<String, JSONObject> grpMap = new HashMap<>();
    private final Map<String, JSONObject> animMap = new HashMap<>();

    static BbScene load(Context ctx, String asset) throws Exception {
        return load(ctx, asset, false);
    }

    /** allDynamic = todo grupo vira osso com lotes proprios (usado no personagem). */
    static BbScene load(Context ctx, String asset, boolean allDynamic) throws Exception {
        BbScene s = new BbScene();
        s.forceDynamic = allDynamic;
        if (asset.startsWith("Quarto")) {
            for (String n : ROOM_SKIP_TOP) s.skipTop.add(n);
        }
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
            s.textures.add(bmp);
            s.texUv.add(new double[]{num(t, "uv_width", resW), num(t, "uv_height", resH)});
        }
        if (nTex == 0) throw new Exception("o arquivo nao tem textura");
        s.staticByTex = new Batch[nTex];

        JSONArray ea = root.getJSONArray("elements");
        for (int i = 0; i < ea.length(); i++) {
            JSONObject e = ea.getJSONObject(i);
            s.elMap.put(e.optString("uuid"), e);
        }
        JSONArray ga = root.optJSONArray("groups");
        if (ga != null) {
            for (int i = 0; i < ga.length(); i++) {
                JSONObject g = ga.getJSONObject(i);
                s.grpMap.put(g.optString("uuid"), g);
            }
        }

        JSONArray an = root.optJSONArray("animations");
        if (an != null && an.length() > 0) {
            int cena = -1, walkI = -1;
            for (int i = 0; i < an.length(); i++) {
                JSONObject a = an.getJSONObject(i);
                String nm = a.optString("name", "anim" + i);
                s.animNames.add(nm);
                s.animLens.add((float) num(a, "length", 8));
                Map<String, JSONObject> set = new HashMap<>();
                JSONObject ans = a.optJSONObject("animators");
                if (ans != null) {
                    Iterator<String> it = ans.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        set.put(k, ans.getJSONObject(k));
                    }
                }
                s.animSets.add(set);
                String low = nm.toLowerCase(java.util.Locale.ROOT);
                if (nm.equals("cena_completa")) cena = i;
                else if (walkI < 0 && (low.contains("walk") || low.contains("andar"))) walkI = i;
            }
            int firstBody = -1;
            for (int i = 0; i < s.animNames.size(); i++) {
                if (!isOverlayName(s.animNames.get(i))) {
                    firstBody = i;
                    break;
                }
            }
            s.defaultAnim = cena >= 0 ? cena : (walkI >= 0 ? walkI : firstBody);
            if (s.defaultAnim >= 0) {
                s.length = s.animLens.get(s.defaultAnim);
                s.animMap.putAll(s.animSets.get(s.defaultAnim));
            }
        }

        s.walk(root.getJSONArray("outliner"), null);
        s.buildOverlays();

        for (int i = 0; i < nTex; i++) {
            if (s.staticByTex[i] != null) s.staticBatches.add(s.staticByTex[i]);
        }
        for (int i = s.groups.size() - 1; i >= 0; i--) {
            Group g = s.groups.get(i);
            if (g.dynamic) g.needsEval = true;
            if (g.needsEval && g.parent != null) g.parent.needsEval = true;
        }
        if (s.triangleCount == 0) throw new Exception("nenhuma peca encontrada");
        return s;
    }

    /** Junta outro .bbmodel na cena (usa as mesmas texturas 0..3), deslocado por (dx, dy, dz). */
    void append(Context ctx, String asset, float dx, float dy, float dz) throws Exception {
        JSONObject root = new JSONObject(readAsset(ctx, asset));
        elMap.clear();
        grpMap.clear();
        animMap.clear();
        JSONArray ea = root.getJSONArray("elements");
        for (int i = 0; i < ea.length(); i++) {
            JSONObject e = ea.getJSONObject(i);
            elMap.put(e.optString("uuid"), e);
        }
        JSONArray ga = root.optJSONArray("groups");
        if (ga != null) {
            for (int i = 0; i < ga.length(); i++) {
                JSONObject g = ga.getJSONObject(i);
                grpMap.put(g.optString("uuid"), g);
            }
        }
        JSONArray an = root.optJSONArray("animations");
        if (an != null && an.length() > 0) {
            JSONObject pick = an.getJSONObject(0);
            for (int i = 0; i < an.length(); i++) {
                JSONObject a = an.getJSONObject(i);
                if ("cena_completa".equals(a.optString("name"))) pick = a;
            }
            JSONObject ans = pick.optJSONObject("animators");
            if (ans != null) {
                Iterator<String> it = ans.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    animMap.put(k, ans.getJSONObject(k));
                }
            }
        }
        skipTop.clear();
        offX = dx;
        offY = dy;
        offZ = dz;
        walk(root.getJSONArray("outliner"), null);
        offX = 0f;
        offY = 0f;
        offZ = 0f;
        for (Batch b : staticByTex) {
            if (b != null && !staticBatches.contains(b)) staticBatches.add(b);
        }
        for (int i = groups.size() - 1; i >= 0; i--) {
            Group g = groups.get(i);
            if (g.dynamic) g.needsEval = true;
            if (g.needsEval && g.parent != null) g.parent.needsEval = true;
        }
    }

    // ------------------------------------------------------------------
    /** Animacoes "de camada" (piscar, balanco, respirar...) tocam sempre, por cima da animacao principal. */
    static boolean isOverlayName(String n) {
        String l = n.toLowerCase(java.util.Locale.ROOT);
        return l.contains("piscar") || l.contains("blink") || l.contains("balanco") || l.contains("balanço")
                || l.contains("respir") || l.contains("breath") || l.contains("overlay")
                || l.contains("camada") || l.startsWith("layer") || l.contains("_layer");
    }

    private void buildOverlays() throws Exception {
        for (int i = 0; i < animNames.size(); i++) {
            if (!isOverlayName(animNames.get(i))) continue;
            Map<String, JSONObject> set = animSets.get(i);
            for (Group g : groups) {
                JSONObject an = set.get(g.uuid);
                if (an == null) continue;
                JSONArray kfs = an.optJSONArray("keyframes");
                if (kfs == null) continue;
                Channel a = channel(kfs, "rotation");
                Channel b = channel(kfs, "position");
                Channel c = channel(kfs, "scale");
                if (a == null && b == null && c == null) continue;
                g.orot = a;
                g.opos = b;
                g.oscl = c;
                g.olen = animLens.get(i);
                g.hasOverlay = true;
            }
        }
    }

    /** Troca a animacao tocada (rearma as curvas de cada grupo). */
    void selectAnimation(int idx) throws Exception {
        if (idx < 0 || idx >= animSets.size()) return;
        Map<String, JSONObject> set = animSets.get(idx);
        for (Group g : groups) {
            JSONObject an = set.get(g.uuid);
            g.rot = null;
            g.pos = null;
            g.scl = null;
            g.animated = false;
            if (an != null) {
                JSONArray kfs = an.optJSONArray("keyframes");
                if (kfs != null) {
                    g.rot = channel(kfs, "rotation");
                    g.pos = channel(kfs, "position");
                    g.scl = channel(kfs, "scale");
                    g.animated = g.rot != null || g.pos != null || g.scl != null;
                }
            }
        }
        length = animLens.get(idx);
    }

    private void walk(JSONArray items, Group parent) throws Exception {
        for (int i = 0; i < items.length(); i++) {
            Object o = items.get(i);
            if (o instanceof String) {
                JSONObject e = elMap.get((String) o);
                if (e != null && e.optBoolean("visibility", true)) {
                    String type = e.optString("type", "cube");
                    if (type.equals("mesh")) addMesh(e, parent);
                    else if (type.equals("cube")) addCube(e, parent);
                }
            } else if (o instanceof JSONObject) {
                JSONObject node = (JSONObject) o;
                String uuid = node.optString("uuid");
                JSONObject def = grpMap.get(uuid);
                // decals com transparencia e o personagem sentado ficam de fora
                String gname = def != null ? def.optString("name", "") : "";
                if (gname.equals("Sombras_e_luz") || gname.equals("Personagem") || gname.equals("Luz_do_abajur")
                        || gname.equals("Anatomia_vulva_adulta") || gname.equals("Onde eles está")) continue;
                if (parent == null && skipTop.contains(gname)) continue;
                Group g = new Group();
                g.uuid = uuid;
                if (def != null) {
                    g.name = def.optString("name", "?");
                    JSONArray org = def.optJSONArray("origin");
                    if (org != null && org.length() >= 3) {
                        g.ox = (float) org.getDouble(0) + offX;
                        g.oy = (float) org.getDouble(1) + offY;
                        g.oz = (float) org.getDouble(2) + offZ;
                    }
                }
                JSONArray rr = def != null ? def.optJSONArray("rotation") : null;
                if (rr != null && rr.length() >= 3) {
                    g.gx = (float) anyNum(rr.opt(0));
                    g.gy = (float) anyNum(rr.opt(1));
                    g.gz = (float) anyNum(rr.opt(2));
                    g.hasBase = g.gx != 0f || g.gy != 0f || g.gz != 0f;
                }
                g.parent = parent;
                g.index = groups.size();
                groups.add(g);
                JSONObject an = animMap.get(uuid);
                if (an != null) {
                    JSONArray kfs = an.optJSONArray("keyframes");
                    if (kfs != null) {
                        g.rot = channel(kfs, "rotation");
                        g.pos = channel(kfs, "position");
                        g.scl = channel(kfs, "scale");
                        g.animated = g.rot != null || g.pos != null || g.scl != null;
                    }
                }
                g.dynamic = forceDynamic || g.animated || (parent != null && parent.dynamic);
                if (g.dynamic) g.batches = new Batch[textures.size()];
                JSONArray kids = node.optJSONArray("children");
                if (kids != null) walk(kids, g);
            }
        }
    }

    private static Channel channel(JSONArray kfs, String name) throws Exception {
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < kfs.length(); i++) {
            JSONObject k = kfs.getJSONObject(i);
            if (name.equals(k.optString("channel"))) list.add(k);
        }
        if (list.isEmpty()) return null;
        Collections.sort(list, (a, b) -> Double.compare(a.optDouble("time", 0), b.optDouble("time", 0)));
        Channel c = new Channel(list.size());
        for (int i = 0; i < list.size(); i++) {
            JSONObject k = list.get(i);
            c.t[i] = (float) k.optDouble("time", 0);
            JSONArray dp = k.optJSONArray("data_points");
            JSONObject p = (dp != null && dp.length() > 0) ? dp.optJSONObject(0) : null;
            if (p != null) {
                c.v[i][0] = (float) anyNum(p.opt("x"));
                c.v[i][1] = (float) anyNum(p.opt("y"));
                c.v[i][2] = (float) anyNum(p.opt("z"));
            }
            c.smooth[i] = "catmullrom".equals(k.optString("interpolation", "linear"));
        }
        return c;
    }

    private Batch target(Group g, int tex) {
        if (tex < 0 || tex >= textures.size()) tex = 0;
        Batch[] arr = (g != null && g.dynamic) ? g.batches : staticByTex;
        if (arr[tex] == null) {
            arr[tex] = new Batch();
            arr[tex].texture = tex;
        }
        return arr[tex];
    }

    private void addMesh(JSONObject e, Group g) throws Exception {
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
                p[k][0] = (float) (o[0] + v.getDouble(0)) + offX;
                p[k][1] = (float) (o[1] + v.getDouble(1)) + offY;
                p[k][2] = (float) (o[2] + v.getDouble(2)) + offZ;
                JSONArray tv = uv == null ? null : uv.optJSONArray(id);
                if (tv != null) {
                    t[k][0] = (float) (tv.getDouble(0) / uw);
                    t[k][1] = (float) (tv.getDouble(1) / uh);
                }
                grow(p[k]);
            }
            float[] nor = newell(p);
            Batch b = target(g, tex);
            for (int k = 1; k < n - 1; k++) {
                b.add(p[0], nor, t[0][0], t[0][1]);
                b.add(p[k], nor, t[k][0], t[k][1]);
                b.add(p[k + 1], nor, t[k + 1][0], t[k + 1][1]);
                triangleCount++;
            }
        }
    }

    private void addCube(JSONObject e, Group g) throws Exception {
        JSONArray fr = e.getJSONArray("from");
        JSONArray to = e.getJSONArray("to");
        float fx = (float) fr.getDouble(0), fy = (float) fr.getDouble(1), fz = (float) fr.getDouble(2);
        float tx = (float) to.getDouble(0), ty = (float) to.getDouble(1), tz = (float) to.getDouble(2);
        fx += offX;
        tx += offX;
        fy += offY;
        ty += offY;
        fz += offZ;
        tz += offZ;
        JSONObject faces = e.getJSONObject("faces");

        String[] names = {"north", "south", "east", "west", "up", "down"};
        // cantos: topo-esquerda, topo-direita, baixo-esquerda, baixo-direita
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
            float[] nor = newell(new float[][]{c[0], c[2], c[3], c[1]});
            Batch b = target(g, tex);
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

    /** Normal de um poligono inteiro (Newell): nao falha se 3 vertices ficarem em linha. */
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

    /** Numero que pode vir como texto ("64") ou como expressao (vira 0). */
    private static double anyNum(Object v) {
        if (v == null) return 0;
        if (v instanceof Number) return ((Number) v).doubleValue();
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (Exception ex) {
            return 0;
        }
    }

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
        InputStream in = name.startsWith("/") ? new java.io.FileInputStream(name) : ctx.getAssets().open(name);
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 21);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }
}
