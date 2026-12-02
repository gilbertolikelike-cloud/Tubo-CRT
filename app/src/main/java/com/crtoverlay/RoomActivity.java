package com.crtoverlay;

import android.app.Activity;
import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.Toast;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * ETAPA 2 do quarto 3D: mostra a MESA do Blockbench (assets/Mesa_v3.bbmodel).
 * Um dedo gira a camera, dois dedos (pinca) aproximam e afastam.
 * Nao mexe em nada do resto do app.
 */
public class RoomActivity extends Activity {

    static final String MODEL_ASSET = "Mesa_v3.bbmodel";

    private GLSurfaceView glView;
    private TableRenderer renderer;
    private ScaleGestureDetector scaler;
    private float lastX, lastY;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new TableRenderer(this);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        scaler = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float nd = renderer.dist / d.getScaleFactor();
                if (nd < 1.2f) nd = 1.2f;
                if (nd > 9f) nd = 9f;
                renderer.dist = nd;
                return true;
            }
        });

        glView.setOnTouchListener((v, e) -> {
            scaler.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    renderer.auto = false;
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
                        renderer.yaw += (e.getX() - lastX) * 0.4f;
                        renderer.pitch += (e.getY() - lastY) * 0.4f;
                        if (renderer.pitch > 89f) renderer.pitch = 89f;
                        if (renderer.pitch < -89f) renderer.pitch = -89f;
                        lastX = e.getX();
                        lastY = e.getY();
                    }
                    break;
                default:
                    break;
            }
            return true;
        });
        setContentView(glView);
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
    static class TableRenderer implements GLSurfaceView.Renderer {

        volatile float yaw = 25f;
        volatile float pitch = 22f;
        volatile float dist = 3.6f;
        volatile boolean auto = true;

        private final Activity act;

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

        private int program;
        private int locMvp, locModel, locTex, locPos, locNor, locUv;

        private final List<FloatBuffer> bufs = new ArrayList<>();
        private final List<Integer> counts = new ArrayList<>();
        private final List<Integer> texIds = new ArrayList<>();
        private boolean ready = false;

        private float cx, cy, cz, scale = 1f / 16f;

        private final float[] proj = new float[16];
        private final float[] view = new float[16];
        private final float[] model = new float[16];
        private final float[] vp = new float[16];
        private final float[] mvp = new float[16];

        TableRenderer(Activity act) {
            this.act = act;
        }

        private static int compile(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) {
                String log = GLES20.glGetShaderInfoLog(s);
                throw new RuntimeException("shader: " + log);
            }
            return s;
        }

        private static boolean isPot(int n) {
            return n > 0 && (n & (n - 1)) == 0;
        }

        private static int upload(Bitmap bmp) {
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

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            GLES20.glClearColor(0.82f, 0.90f, 0.96f, 1f);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glDisable(GLES20.GL_CULL_FACE);
            ready = false;
            bufs.clear();
            counts.clear();
            texIds.clear();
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

                BbModel m = BbModel.load(act, MODEL_ASSET);

                List<Integer> glTex = new ArrayList<>();
                for (Bitmap b : m.textures) {
                    glTex.add(upload(b));
                    b.recycle();
                }
                for (BbModel.Batch b : m.batches) {
                    FloatBuffer fb = ByteBuffer.allocateDirect(b.floats * 4)
                            .order(ByteOrder.nativeOrder()).asFloatBuffer();
                    fb.put(b.data, 0, b.floats);
                    fb.position(0);
                    bufs.add(fb);
                    counts.add(b.vertexCount());
                    texIds.add(glTex.get(b.texture));
                }
                cx = (m.minX + m.maxX) / 2f;
                cy = (m.minY + m.maxY) / 2f;
                cz = (m.minZ + m.maxZ) / 2f;
                ready = true;
                Log.i("RoomActivity", "mesa carregada: " + m.triangleCount + " triangulos");
            } catch (Throwable t) {
                Log.e("RoomActivity", "erro ao carregar a mesa", t);
                final String msg = String.valueOf(t.getMessage());
                act.runOnUiThread(() -> Toast.makeText(act,
                        "Erro ao carregar a mesa: " + msg, Toast.LENGTH_LONG).show());
            }
        }

        @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            float aspect = (float) w / (float) Math.max(h, 1);
            Matrix.perspectiveM(proj, 0, 45f, aspect, 0.05f, 60f);
        }

        @Override public void onDrawFrame(GL10 gl) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            if (!ready) return;

            if (auto) yaw += 0.35f;

            Matrix.setLookAtM(view, 0, 0f, 0f, dist, 0f, 0f, 0f, 0f, 1f, 0f);
            Matrix.setIdentityM(model, 0);
            Matrix.rotateM(model, 0, pitch, 1f, 0f, 0f);
            Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f);
            Matrix.scaleM(model, 0, scale, scale, scale);
            Matrix.translateM(model, 0, -cx, -cy, -cz);
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

            GLES20.glUseProgram(program);
            GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(locModel, 1, false, model, 0);
            GLES20.glUniform1i(locTex, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);

            final int stride = 8 * 4;
            for (int i = 0; i < bufs.size(); i++) {
                FloatBuffer fb = bufs.get(i);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds.get(i));
                fb.position(0);
                GLES20.glVertexAttribPointer(locPos, 3, GLES20.GL_FLOAT, false, stride, fb);
                GLES20.glEnableVertexAttribArray(locPos);
                fb.position(3);
                GLES20.glVertexAttribPointer(locNor, 3, GLES20.GL_FLOAT, false, stride, fb);
                GLES20.glEnableVertexAttribArray(locNor);
                fb.position(6);
                GLES20.glVertexAttribPointer(locUv, 2, GLES20.GL_FLOAT, false, stride, fb);
                GLES20.glEnableVertexAttribArray(locUv);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, counts.get(i));
            }
            GLES20.glDisableVertexAttribArray(locPos);
            GLES20.glDisableVertexAttribArray(locNor);
            GLES20.glDisableVertexAttribArray(locUv);
        }
    }
}
