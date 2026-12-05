package com.crtoverlay;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * QUARTO 3D - versao NOSSA (OpenGL ES 2.0 puro, sem biblioteca).
 * Mostra o quarto inteiro (assets/Mesa_Cena_Leitura.bbmodel) com as animacoes tocando.
 * Um dedo gira a camera, pinca da zoom. Canto da tela: FPS. Botao "Carga" repete a cena 4x/16x.
 */
public class RoomActivity extends Activity {

    static final String MODEL_ASSET = "Quarto_Realista.bbmodel";

    private GLSurfaceView glView;
    private SceneRenderer renderer;
    private final FpsMeter meter = new FpsMeter();
    private OrbitCam.Touch touch;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new SceneRenderer(this, meter);
        glView.setPreserveEGLContextOnPause(true);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        glView.setOnTouchListener(new GameInput());
        setContentView(glView);
        HudOverlay.attach(this, meter, this::pickFile, this::deleteActive);
    }

    private static final int REQ_IMPORT = 77;

    void pickFile() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        startActivityForResult(it, REQ_IMPORT);
    }

    private String displayName(Uri uri) {
        String name = null;
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Exception ignored) {
        }
        return name == null ? "personagem" : name;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMPORT || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        String shown = displayName(uri);
        String low = shown.toLowerCase(java.util.Locale.ROOT);
        if (!low.endsWith(".bbmodel")) {
            String ext = low.contains(".") ? low.substring(low.lastIndexOf('.')) : "(sem extensao)";
            Toast.makeText(this, "Formato " + ext + " ainda nao e suportado. Por enquanto so .bbmodel (Blockbench).",
                    Toast.LENGTH_LONG).show();
            return;
        }
        File out = null;
        try {
            String base = shown.replaceAll("(?i)\\.bbmodel$", "").replaceAll("[^A-Za-z0-9_-]", "_");
            if (base.isEmpty()) base = "personagem";
            File dir = new File(getFilesDir(), "chars");
            dir.mkdirs();
            out = new File(dir, base + ".bbmodel");
            long total = 0;
            int first = -1;
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (first < 0) {
                        for (int i = 0; i < n; i++) {
                            if (!Character.isWhitespace(buf[i])) {
                                first = buf[i];
                                break;
                            }
                        }
                    }
                    total += n;
                    if (total > 60L * 1024 * 1024) throw new Exception("arquivo maior que 60 MB");
                    os.write(buf, 0, n);
                }
            }
            if (first != '{') throw new Exception("o arquivo nao parece um .bbmodel valido");
            Toast.makeText(this, "Importado: " + base + " (" + (total / 1024 / 1024) + " MB). Carregando...",
                    Toast.LENGTH_SHORT).show();
            final SceneRenderer r = renderer;
            r.requestRebuild();
        } catch (Exception e) {
            if (out != null) out.delete();
            Toast.makeText(this, "Nao consegui importar: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** Lista os personagens importados e deixa apagar um (ou todos). */
    void deleteActive() {
        final String[] names = Player.NAMES;
        final String[] files = Player.FILES;
        final List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < files.length && i < names.length; i++) {
            if (files[i] != null) idx.add(i);
        }
        if (idx.isEmpty()) {
            Toast.makeText(this, "Nenhum personagem importado", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] items = new String[idx.size() + 1];
        for (int k = 0; k < idx.size(); k++) items[k] = "Apagar: " + names[idx.get(k)];
        items[idx.size()] = "Apagar TODOS os importados";
        new android.app.AlertDialog.Builder(this)
                .setTitle("Personagens importados")
                .setItems(items, (d, which) -> {
                    if (which == idx.size()) {
                        for (int i : idx) new File(files[i]).delete();
                    } else {
                        new File(files[idx.get(which)]).delete();
                    }
                    final SceneRenderer r = renderer;
                    r.requestRebuild();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override protected void onPause() {
        super.onPause();
        glView.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        glView.onResume();
    }

    // ------------------------------------------------------------------
    static final class Draw {
        int vbo;
        int count;
        int tex;
    }

    static class SceneRenderer implements GLSurfaceView.Renderer {

        private static final String VERT =
                "uniform mat4 uMvp;\n" +
                "uniform mat4 uModel;\n" +
                "attribute vec3 aPos;\n" +
                "attribute vec3 aNor;\n" +
                "attribute vec2 aUv;\n" +
                "varying vec3 vNor;\n" +
                "varying vec2 vUv;\n" +
                "void main() {\n" +
                "  gl_Position = uMvp * vec4(aPos, 1.0);\n" +
                "  vNor = (uModel * vec4(aNor, 0.0)).xyz;\n" +
                "  vUv = aUv;\n" +
                "}\n";

        private static final String FRAG =
                "precision mediump float;\n" +
                "uniform sampler2D uTex;\n" +
                "varying vec3 vNor;\n" +
                "varying vec2 vUv;\n" +
                "void main() {\n" +
                "  vec4 c = texture2D(uTex, vUv);\n" +
                "  if (c.a < 0.1) discard;\n" +
                "  vec3 n = normalize(vNor);\n" +
                "  if (!gl_FrontFacing) n = -n;\n" +
                "  float l = max(dot(n, normalize(vec3(0.4, 0.8, 0.6))), 0.0);\n" +
                "  gl_FragColor = vec4(c.rgb * (0.45 + 0.55 * l), 1.0);\n" +
                "}\n";

        private final Activity act;
        private final FpsMeter meter;

        private int program;
        private int locMvp, locModel, locTex, locPos, locNor, locUv;

        private BbScene scene;
        private final List<Draw> staticDraws = new ArrayList<>();
        private Draw[][] groupDraws;
        private float[][] world;
        private boolean ready = false;
        private long startNs;
        private long lastNs;
        private CharRender[] chars = new CharRender[0];
        private final java.util.Map<String, CharRender> cache = new java.util.HashMap<>();
        private float aspect = 1f;
        private float curDt = 0.016f;
        private float camX = 0f, camZ = 0f;
        private float fcx, fcy, fcz;
        private float lastEx, lastEy, lastEz;
        private boolean wasFree = false;

        private final float[] proj = new float[16];
        private final float[] view = new float[16];
        private final float[] vp = new float[16];
        private final float[] base = new float[16];
        private final float[] model = new float[16];
        private final float[] mvp = new float[16];
        private final float[] local = new float[16];
        private final float[] eye = new float[3];
        private final float[] rot = new float[3];
        private final float[] pos = new float[3];
        private final float[] scl = new float[3];

        SceneRenderer(Activity act, FpsMeter meter) {
            this.act = act;
            this.meter = meter;
        }

        private static int compile(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) throw new RuntimeException("shader: " + GLES20.glGetShaderInfoLog(s));
            return s;
        }

        private static boolean isPot(int n) {
            return n > 0 && (n & (n - 1)) == 0;
        }

        private static int uploadTexture(Bitmap bmp) {
            int[] id = new int[1];
            GLES20.glGenTextures(1, id, 0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
            boolean pot = isPot(bmp.getWidth()) && isPot(bmp.getHeight());
            boolean big = pot && bmp.getWidth() >= 512;
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER,
                    big ? GLES20.GL_LINEAR_MIPMAP_LINEAR : (pot ? GLES20.GL_NEAREST : GLES20.GL_LINEAR));
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER,
                    big ? GLES20.GL_LINEAR : (pot ? GLES20.GL_NEAREST : GLES20.GL_LINEAR));
            int wrap = pot ? GLES20.GL_REPEAT : GLES20.GL_CLAMP_TO_EDGE;
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
            if (big) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            return id[0];
        }

        private static Draw makeDraw(BbScene.Batch b, int texId) {
            FloatBuffer fb = ByteBuffer.allocateDirect(b.floats * 4)
                    .order(ByteOrder.nativeOrder()).asFloatBuffer();
            fb.put(b.data, 0, b.floats);
            fb.position(0);
            int[] id = new int[1];
            GLES20.glGenBuffers(1, id, 0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, b.floats * 4, fb, GLES20.GL_STATIC_DRAW);
            Draw d = new Draw();
            d.vbo = id[0];
            d.count = b.vertexCount();
            d.tex = texId;
            return d;
        }

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            GLES20.glClearColor(0.82f, 0.90f, 0.96f, 1f);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glDisable(GLES20.GL_CULL_FACE);
            ready = false;
            staticDraws.clear();
            try {
                program = GLES20.glCreateProgram();
                GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, VERT));
                GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, FRAG));
                GLES20.glLinkProgram(program);
                locMvp = GLES20.glGetUniformLocation(program, "uMvp");
                locModel = GLES20.glGetUniformLocation(program, "uModel");
                locTex = GLES20.glGetUniformLocation(program, "uTex");
                locPos = GLES20.glGetAttribLocation(program, "aPos");
                locNor = GLES20.glGetAttribLocation(program, "aNor");
                locUv = GLES20.glGetAttribLocation(program, "aUv");

                scene = BbScene.load(act, MODEL_ASSET);
                // mesa certa (sem o personagem sentado), alinhada com a cadeira do quarto
                scene.append(act, "Mesa_Cena_Leitura.bbmodel", 38.1f, 0f, -34.1f);

                int[] glTex = new int[scene.textures.size()];
                for (int i = 0; i < glTex.length; i++) {
                    glTex[i] = uploadTexture(scene.textures.get(i));
                    scene.textures.get(i).recycle();
                }
                for (BbScene.Batch b : scene.staticBatches) {
                    staticDraws.add(makeDraw(b, glTex[b.texture]));
                }
                int n = scene.groups.size();
                groupDraws = new Draw[n][];
                world = new float[n][16];
                for (int i = 0; i < n; i++) {
                    BbScene.Group g = scene.groups.get(i);
                    Matrix.setIdentityM(world[i], 0);
                    if (!g.dynamic || g.batches == null) continue;
                    List<Draw> list = new ArrayList<>();
                    for (BbScene.Batch b : g.batches) {
                        if (b != null && b.floats > 0) list.add(makeDraw(b, glTex[b.texture]));
                    }
                    if (!list.isEmpty()) groupDraws[i] = list.toArray(new Draw[0]);
                }
                startNs = System.nanoTime();
                lastNs = startNs;
                Player.load(act);
                cache.clear();
                chars = new CharRender[0];
                requestRebuild();
                ready = true;
                meter.reset();
                Log.i("RoomActivity", "cena carregada: " + scene.triangleCount + " triangulos, "
                        + n + " grupos");
            } catch (Throwable t) {
                Log.e("RoomActivity", "erro ao carregar a cena", t);
                final String msg = String.valueOf(t.getMessage());
                act.runOnUiThread(() -> Toast.makeText(act,
                        "Erro ao carregar o quarto: " + msg, Toast.LENGTH_LONG).show());
            }
        }

        private void toast(final String msg) {
            act.runOnUiThread(() -> Toast.makeText(act, msg, Toast.LENGTH_LONG).show());
        }

        private CharRender get(String key, float h) throws Exception {
            CharRender c = cache.get(key);
            if (c == null) {
                c = new CharRender(key, h);
                cache.put(key, c);
            }
            return c;
        }

        private static void writeMarker(File f, String text) {
            try (FileOutputStream fo = new FileOutputStream(f)) {
                fo.write(text.getBytes("UTF-8"));
            } catch (Exception ignored) {
            }
        }

        // Fila de carregamento: o jogo abre rapido e os personagens entram um por quadro.
        // Todo trabalho de GPU roda DENTRO do onDrawFrame (so ali existe contexto de GPU garantido).
        private final List<String[]> wanted = new ArrayList<>();   // {chave, nome, arquivo ou "", altura}
        private volatile boolean rebuildPending = false;
        private int wantedPos = -1;

        /** Pede a (re)leitura da lista de personagens. Seguro de chamar de qualquer thread. */
        void requestRebuild() {
            rebuildPending = true;
        }

        private void scanWanted() {
            File dir = new File(act.getFilesDir(), "chars");
            File marker = new File(dir, ".loading");
            if (marker.exists()) {
                // a ultima tentativa nao terminou (travou ou foi fechada a forca): remove o arquivo culpado
                String bad = "";
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(marker))) {
                    bad = String.valueOf(br.readLine());
                } catch (Exception ignored) {
                }
                if (new File(dir, bad).delete()) {
                    toast("O arquivo " + bad + " travou o app da ultima vez e foi removido.");
                }
                marker.delete();
            }
            wanted.clear();
            wanted.add(new String[]{"Personagem_T_pose.bbmodel", "Homem", "", "0"});
            wanted.add(new String[]{"Fernanda_animada.bbmodel", "Fernanda", "", "0"});
            File[] fs = dir.listFiles();
            if (fs != null) {
                java.util.Arrays.sort(fs);
                for (File f : fs) {
                    String fn = f.getName();
                    if (!fn.endsWith(".bbmodel")) continue;
                    wanted.add(new String[]{f.getAbsolutePath(), fn.substring(0, fn.length() - 8),
                            f.getAbsolutePath(), "22"});
                }
            }
            wantedPos = 0;
        }

        /** Chamado a cada quadro: carrega UM personagem por vez. */
        private void stepLoad() {
            if (rebuildPending) {
                rebuildPending = false;
                scanWanted();
            }
            if (wantedPos < 0) return;
            while (wantedPos < wanted.size() && cache.containsKey(wanted.get(wantedPos)[0])) wantedPos++;
            if (wantedPos >= wanted.size()) {
                finishLoad();
                wantedPos = -1;
                return;
            }
            String[] w = wanted.get(wantedPos);
            wantedPos++;
            File marker = new File(new File(act.getFilesDir(), "chars"), ".loading");
            boolean imported = !w[2].isEmpty();
            try {
                if (imported) {
                    toast("Carregando " + w[1] + "...");
                    writeMarker(marker, new File(w[2]).getName());
                }
                CharRender cr = get(w[0], Float.parseFloat(w[3]));
                if (imported) marker.delete();
                if (cr.triangles() > 80000) {
                    toast(w[1] + " e pesado (" + (cr.triangles() / 1000) + " mil triangulos)");
                }
            } catch (Throwable t) {
                if (imported) marker.delete();
                Log.e("RoomActivity", "erro ao abrir " + w[1], t);
                toast("Nao consegui abrir " + w[1] + " (" + t.getClass().getSimpleName() + ")"
                        + (imported ? ". Removido." : ""));
                if (imported) new File(w[2]).delete();
                wantedPos--;
                wanted.remove(wantedPos);
            }
            refreshRoster();
        }

        private void refreshRoster() {
            List<CharRender> list = new ArrayList<>();
            List<String> names = new ArrayList<>();
            List<String> files = new ArrayList<>();
            for (String[] w : wanted) {
                CharRender c = cache.get(w[0]);
                if (c == null) continue;
                list.add(c);
                names.add(w[1]);
                files.add(w[2].isEmpty() ? null : w[2]);
            }
            if (list.isEmpty()) return;
            chars = list.toArray(new CharRender[0]);
            Player.setRoster(names.toArray(new String[0]), files.toArray(new String[0]));
            for (int i = 0; i < chars.length && i < Player.ALL.length; i++) {
                Player.ALL[i].setAnims(chars[i].animNames());
            }
        }

        private void finishLoad() {
            java.util.Set<String> used = new java.util.HashSet<>();
            for (String[] w : wanted) used.add(w[0]);
            java.util.Iterator<java.util.Map.Entry<String, CharRender>> it = cache.entrySet().iterator();
            while (it.hasNext()) {
                java.util.Map.Entry<String, CharRender> e = it.next();
                if (!used.contains(e.getKey())) {
                    e.getValue().release();
                    it.remove();
                }
            }
            refreshRoster();
            meter.reset();
        }

        private void drawChars() {
            Player[] all = Player.ALL;
            Player act0 = Player.I;
            for (int i = 0; i < chars.length && i < all.length; i++) {
                if (chars[i] == null) continue;
                // so desenha quem esta perto do personagem controlado (poupa FPS com muitos personagens)
                float dx = all[i].x - act0.x, dz = all[i].z - act0.z;
                if (i != Player.active && dx * dx + dz * dz > 45f * 45f) continue;
                chars[i].draw(all[i], i == Player.active && Player.firstPerson);
            }
        }

        /** Um personagem do Blockbench: cada grupo vira um osso. Animado (keyframes) ou balanco do codigo. */
        private final class CharRender {
            private final boolean animated;
            private final BbScene sc;
            private final List<Draw> stat = new ArrayList<>();
            private final Draw[][] draws;
            private final float[][] world;
            private final float[] rest, swing;
            private int head = -1;
            private float idleT = 0f;
            private final float[] base = new float[16];
            private final float[] r = new float[3], p = new float[3], s = new float[3];

            private float scale = 1f, yOff = 0f;
            private final int[] texIds;
            private final boolean[] inHead;
            private final float[] sAng, sVel;
            private int curAnim = -1, idleIdx = -1, runIdx = -1, jumpIdx = -1, walkIdx = -1;

            int triangles() {
                return sc.triangleCount;
            }

            CharRender(String asset, float targetHeight) throws Exception {
                sc = BbScene.load(act, asset, true);
                this.animated = sc.defaultAnim >= 0;   // so com animacoes de camada = corpo usa o balanco do codigo
                if (targetHeight > 0f && sc.maxY - sc.minY > 1f) {
                    scale = targetHeight / (sc.maxY - sc.minY);
                    yOff = -sc.minY;
                }
                int[] tex = new int[sc.textures.size()];
                texIds = tex;
                for (int i = 0; i < tex.length; i++) {
                    tex[i] = uploadTexture(sc.textures.get(i));
                    sc.textures.get(i).recycle();
                }
                for (BbScene.Batch b : sc.staticBatches) stat.add(makeDraw(b, tex[b.texture]));
                int n = sc.groups.size();
                draws = new Draw[n][];
                world = new float[n][16];
                rest = new float[n];
                swing = new float[n];
                inHead = new boolean[n];
                sAng = new float[2 * n];
                sVel = new float[2 * n];
                for (int i = 0; i < n; i++) {
                    BbScene.Group g = sc.groups.get(i);
                    String nm = g.name;
                    String ln0 = nm.toLowerCase(java.util.Locale.ROOT);
                    if (!animated) {
                        if (ln0.equals("braco_d")) {
                            rest[i] = 80f;
                            swing[i] = 1f;
                        } else if (ln0.equals("braco_e")) {
                            rest[i] = -80f;
                            swing[i] = -1f;
                        } else if (ln0.equals("perna_d")) {
                            swing[i] = -1f;
                        } else if (ln0.equals("perna_e")) {
                            swing[i] = 1f;
                        }
                    }
                    if (ln0.equals("cabeca")) head = i;
                    // mechas de cabelo e grupos "mola_" ganham fisica de mola
                    if (ln0.startsWith("franja_") || ln0.startsWith("lateral_") || ln0.startsWith("tras_")
                            || ln0.startsWith("mola_")) {
                        g.spring = true;
                    }
                    if (g.batches == null) continue;
                    List<Draw> list = new ArrayList<>();
                    for (BbScene.Batch b : g.batches) {
                        if (b != null && b.floats > 0) list.add(makeDraw(b, tex[b.texture]));
                    }
                    if (!list.isEmpty()) draws[i] = list.toArray(new Draw[0]);
                }
                if (head >= 0) {
                    for (int i = 0; i < n; i++) {
                        BbScene.Group anc = sc.groups.get(i);
                        while (anc != null) {
                            if (anc.index == head) {
                                inHead[i] = true;
                                break;
                            }
                            anc = anc.parent;
                        }
                    }
                }
                if (animated) {
                    for (int i = 0; i < sc.animNames.size(); i++) {
                        String ln = sc.animNames.get(i).toLowerCase(java.util.Locale.ROOT);
                        if (ln.equals("idle") || ln.contains("parado")) idleIdx = i;
                        else if (ln.contains("correr") || ln.equals("run")) runIdx = i;
                        else if (ln.contains("pul") || ln.contains("jump")) jumpIdx = i;
                        else if (ln.contains("andar") || ln.contains("walk")) walkIdx = i;
                    }
                    if (walkIdx < 0) walkIdx = sc.defaultAnim;
                    sc.selectAnimation(walkIdx);
                    curAnim = walkIdx;
                    // parado (sem animacao idle) = instante da andada em que as pernas ficam mais retas
                    float best = 1e9f;
                    for (int k = 0; k < 32; k++) {
                        float t = sc.length * k / 32f;
                        float sum = 0f;
                        for (BbScene.Group g : sc.groups) {
                            if (g.animated && (g.name.equals("Perna_D") || g.name.equals("Perna_E"))) {
                                g.pose(t, r, p, s);
                                sum += Math.abs(r[0]);
                            }
                        }
                        if (sum < best) {
                            best = sum;
                            idleT = t;
                        }
                    }
                }
            }

            String[] animNames() {
                return sc.animNames.toArray(new String[0]);
            }

            /** Libera texturas e buffers da GPU (ao apagar o personagem). */
            void release() {
                int[] one = new int[1];
                for (int t : texIds) {
                    one[0] = t;
                    GLES20.glDeleteTextures(1, one, 0);
                }
                for (Draw d : stat) {
                    one[0] = d.vbo;
                    GLES20.glDeleteBuffers(1, one, 0);
                }
                for (Draw[] ds : draws) {
                    if (ds == null) continue;
                    for (Draw d : ds) {
                        one[0] = d.vbo;
                        GLES20.glDeleteBuffers(1, one, 0);
                    }
                }
            }

            void draw(Player pl, boolean hideHead) {
                BbScene.overlayClock = pl.clock;
                // fisica de mola nas mechas: elas ficam para tras do movimento e voltam balancando
                float hr = (float) Math.toRadians(pl.heading);
                float vf = pl.vx * (float) Math.sin(hr) + pl.vz * (float) Math.cos(hr);
                float vl = pl.vx * (float) Math.cos(hr) - pl.vz * (float) Math.sin(hr);
                float dts = Math.min(curDt, 0.05f);
                for (int i = 0; i < sc.groups.size(); i++) {
                    BbScene.Group sg = sc.groups.get(i);
                    if (!sg.spring) continue;
                    float k = 90f + (i % 5) * 15f;
                    float tx = Math.max(-30f, Math.min(30f, vf * 0.5f));
                    float tz = Math.max(-30f, Math.min(30f, -vl * 0.5f));
                    int b2 = i * 2;
                    sVel[b2] += (k * (tx - sAng[b2]) - 9f * sVel[b2]) * dts;
                    sAng[b2] += sVel[b2] * dts;
                    sVel[b2 + 1] += (k * (tz - sAng[b2 + 1]) - 9f * sVel[b2 + 1]) * dts;
                    sAng[b2 + 1] += sVel[b2 + 1] * dts;
                    sg.sx = sAng[b2];
                    sg.sz = sAng[b2 + 1];
                }
                Matrix.setIdentityM(base, 0);
                Matrix.translateM(base, 0, pl.x, pl.y, pl.z);
                Matrix.rotateM(base, 0, pl.heading, 0f, 1f, 0f);
                Matrix.scaleM(base, 0, scale, scale, scale);
                Matrix.translateM(base, 0, 0f, yOff, 0f);
                float t = 0f, sw = 0f;
                if (animated) {
                    int want;
                    float tt;
                    if (pl.animSel >= 0 && pl.animSel < sc.animNames.size()) {
                        want = pl.animSel;
                        tt = pl.clock;
                    } else if (pl.y > 0.01f && jumpIdx >= 0) {
                        want = jumpIdx;
                        tt = pl.airT;
                    } else if (pl.walk > 0.05f) {
                        want = (pl.running && runIdx >= 0) ? runIdx : walkIdx;
                        tt = pl.animT;
                    } else if (idleIdx >= 0) {
                        want = idleIdx;
                        tt = pl.clock;
                    } else {
                        want = walkIdx;
                        tt = -1f;
                    }
                    if (want != curAnim) {
                        try {
                            sc.selectAnimation(want);
                        } catch (Exception ex) {
                            Log.e("RoomActivity", "animacao", ex);
                        }
                        curAnim = want;
                    }
                    float len = Math.max(sc.length, 0.01f);
                    if (tt < 0f) t = idleT;
                    else if (want == jumpIdx && pl.animSel < 0) t = Math.min(tt, len - 0.01f);
                    else t = tt % len;
                } else {
                    sw = (float) Math.sin(pl.phase) * 40f * pl.walk;
                }
                List<BbScene.Group> gs = sc.groups;
                for (int i = 0; i < gs.size(); i++) {
                    BbScene.Group g = gs.get(i);
                    float[] w = world[i];
                    float[] pw = g.parent != null ? world[g.parent.index] : base;
                    if ((animated && g.animated) || g.hasBase || g.hasOverlay || g.spring) {
                        g.pose(t, r, p, s);
                        Matrix.setIdentityM(local, 0);
                        Matrix.translateM(local, 0, g.ox + p[0], g.oy + p[1], g.oz + p[2]);
                        BbScene.rotate(local, r[0], r[1], r[2]);
                        Matrix.scaleM(local, 0, s[0], s[1], s[2]);
                        Matrix.translateM(local, 0, -g.ox, -g.oy, -g.oz);
                        Matrix.multiplyMM(w, 0, pw, 0, local, 0);
                    } else if (!animated && (rest[i] != 0f || swing[i] != 0f)) {
                        Matrix.setIdentityM(local, 0);
                        Matrix.translateM(local, 0, g.ox, g.oy, g.oz);
                        Matrix.rotateM(local, 0, sw * swing[i], 1f, 0f, 0f);
                        Matrix.rotateM(local, 0, rest[i], 0f, 0f, 1f);
                        Matrix.translateM(local, 0, -g.ox, -g.oy, -g.oz);
                        Matrix.multiplyMM(w, 0, pw, 0, local, 0);
                    } else {
                        System.arraycopy(pw, 0, w, 0, 16);
                    }
                }
                Matrix.multiplyMM(mvp, 0, vp, 0, base, 0);
                GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0);
                GLES20.glUniformMatrix4fv(locModel, 1, false, base, 0);
                for (int i = 0; i < stat.size(); i++) drawList(stat.get(i));
                for (int i = 0; i < draws.length; i++) {
                    Draw[] ds = draws[i];
                    if (ds == null) continue;
                    if (hideHead && inHead[i]) continue;
                    Matrix.multiplyMM(mvp, 0, vp, 0, world[i], 0);
                    GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0);
                    GLES20.glUniformMatrix4fv(locModel, 1, false, world[i], 0);
                    for (int j = 0; j < ds.length; j++) drawList(ds[j]);
                }
            }
        }

        @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            aspect = (float) w / (float) Math.max(h, 1);
            Matrix.perspectiveM(proj, 0, OrbitCam.FOV, aspect, OrbitCam.NEAR, OrbitCam.FAR);
        }

        private void updatePose(float time) {
            List<BbScene.Group> gs = scene.groups;
            for (int i = 0; i < gs.size(); i++) {
                BbScene.Group g = gs.get(i);
                if (!g.needsEval) continue;
                float[] w = world[i];
                float[] pw = g.parent != null ? world[g.parent.index] : null;
                if (!g.animated) {
                    if (pw == null) Matrix.setIdentityM(w, 0);
                    else System.arraycopy(pw, 0, w, 0, 16);
                    continue;
                }
                g.pose(time, rot, pos, scl);
                Matrix.setIdentityM(local, 0);
                Matrix.translateM(local, 0, g.ox + pos[0], g.oy + pos[1], g.oz + pos[2]);
                BbScene.rotate(local, rot[0], rot[1], rot[2]);
                Matrix.scaleM(local, 0, scl[0], scl[1], scl[2]);
                Matrix.translateM(local, 0, -g.ox, -g.oy, -g.oz);
                if (pw == null) System.arraycopy(local, 0, w, 0, 16);
                else Matrix.multiplyMM(w, 0, pw, 0, local, 0);
            }
        }

        private void drawList(Draw d) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, d.tex);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, d.vbo);
            final int stride = 8 * 4;
            GLES20.glVertexAttribPointer(locPos, 3, GLES20.GL_FLOAT, false, stride, 0);
            GLES20.glVertexAttribPointer(locNor, 3, GLES20.GL_FLOAT, false, stride, 12);
            GLES20.glVertexAttribPointer(locUv, 2, GLES20.GL_FLOAT, false, stride, 24);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, d.count);
        }

        @Override public void onDrawFrame(GL10 gl) {
            meter.begin();
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            if (!ready) {
                meter.end();
                return;
            }
            stepLoad();
            int copies = HudOverlay.copies;
            meter.setInfo("JOGO TESTE (nosso)", scene.triangleCount * copies);

            double sec = (System.nanoTime() - startNs) / 1e9;
            updatePose((float) (sec % scene.length));

            long nowNs = System.nanoTime();
            float dt = Math.min((nowNs - lastNs) / 1e9f, 0.05f);
            lastNs = nowNs;
            curDt = dt;
            OrbitCam c = OrbitCam.I;
            for (int i = 0; i < Player.ALL.length; i++) {
                boolean act0 = i == Player.active && !Player.freeCam;
                Player.ALL[i].update(dt, act0 ? GameInput.joyX : 0f, act0 ? GameInput.joyY : 0f,
                        c.yaw, i == Player.active);
            }
            Player pl = Player.I;
            Matrix.perspectiveM(proj, 0, OrbitCam.I.fov, aspect, OrbitCam.NEAR, OrbitCam.FAR);
            if (Player.switchT > 0f) Player.switchT = Math.max(0f, Player.switchT - dt * 1.1f);
            double yr = Math.toRadians(c.yaw), pr = Math.toRadians(c.pitch);
            float fdx = (float) (-Math.sin(yr) * Math.cos(pr));
            float fdy = (float) -Math.sin(pr);
            float fdz = (float) (-Math.cos(yr) * Math.cos(pr));
            if (Player.freeCam) {
                if (!wasFree) {
                    fcx = lastEx;
                    fcy = lastEy;
                    fcz = lastEz;
                    wasFree = true;
                }
                float sp = 45f * dt;
                float rx = (float) Math.cos(yr), rz = (float) -Math.sin(yr);
                fcx += (fdx * GameInput.joyY + rx * GameInput.joyX) * sp;
                fcy += fdy * GameInput.joyY * sp;
                fcz += (fdz * GameInput.joyY + rz * GameInput.joyX) * sp;
                Matrix.setLookAtM(view, 0, fcx, fcy, fcz, fcx + fdx, fcy + fdy, fcz + fdz, 0f, 1f, 0f);
                lastEx = fcx;
                lastEy = fcy;
                lastEz = fcz;
            } else if (Player.firstPerson) {
                wasFree = false;
                camX = pl.x;
                camZ = pl.z;
                float ex = pl.x, ey = pl.y + 21f, ez = pl.z;
                Matrix.setLookAtM(view, 0, ex, ey, ez, ex + fdx, ey + fdy, ez + fdz, 0f, 1f, 0f);
                lastEx = ex;
                lastEy = ey;
                lastEz = ez;
            } else {
                wasFree = false;
                float k = Math.min(1f, dt * (Player.switchT > 0f ? 3f : 12f));
                camX += (pl.x - camX) * k;
                camZ += (pl.z - camZ) * k;
                float zoom = 1f;
                if (Player.switchT > 0f) zoom += 0.9f * (float) Math.sin(Math.PI * (1f - Player.switchT));
                float d = c.dist * zoom;
                float ty = 11f + pl.y * 0.6f;
                float ex = camX + d * (float) (Math.sin(yr) * Math.cos(pr));
                float ey = Math.max(ty + d * (float) Math.sin(pr), 2f);
                float ez = camZ + d * (float) (Math.cos(yr) * Math.cos(pr));
                Matrix.setLookAtM(view, 0, ex, ey, ez, camX, ty, camZ, 0f, 1f, 0f);
                lastEx = ex;
                lastEy = ey;
                lastEz = ez;
            }
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0);

            GLES20.glUseProgram(program);
            GLES20.glUniform1i(locTex, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glEnableVertexAttribArray(locPos);
            GLES20.glEnableVertexAttribArray(locNor);
            GLES20.glEnableVertexAttribArray(locUv);

            for (int k = 0; k < copies; k++) {
                Matrix.setIdentityM(base, 0);
                base[12] = k * 0.01f;

                Matrix.multiplyMM(mvp, 0, vp, 0, base, 0);
                GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0);
                GLES20.glUniformMatrix4fv(locModel, 1, false, base, 0);
                for (int i = 0; i < staticDraws.size(); i++) drawList(staticDraws.get(i));

                for (int i = 0; i < groupDraws.length; i++) {
                    Draw[] ds = groupDraws[i];
                    if (ds == null) continue;
                    Matrix.multiplyMM(model, 0, base, 0, world[i], 0);
                    Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
                    GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0);
                    GLES20.glUniformMatrix4fv(locModel, 1, false, model, 0);
                    for (int j = 0; j < ds.length; j++) drawList(ds[j]);
                }
            }
            drawChars();
            GLES20.glDisableVertexAttribArray(locPos);
            GLES20.glDisableVertexAttribArray(locNor);
            GLES20.glDisableVertexAttribArray(locUv);
            meter.end();
        }
    }
}
