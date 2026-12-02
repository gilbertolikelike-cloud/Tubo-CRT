package com.crtoverlay;

import android.app.Activity;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.MotionEvent;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * ETAPA 1 do quarto 3D: so prova que o OpenGL ES funciona no aparelho e no build.
 * Mostra um cubo colorido girando; arrastar o dedo gira o cubo.
 * Nao mexe em nada do resto do app.
 */
public class RoomActivity extends Activity {

    private GLSurfaceView glView;
    private CubeRenderer renderer;
    private float lastX, lastY;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new CubeRenderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        glView.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getX();
                    lastY = e.getY();
                    break;
                case MotionEvent.ACTION_MOVE:
                    renderer.yaw += (e.getX() - lastX) * 0.4f;
                    renderer.pitch += (e.getY() - lastY) * 0.4f;
                    if (renderer.pitch > 89f) renderer.pitch = 89f;
                    if (renderer.pitch < -89f) renderer.pitch = -89f;
                    lastX = e.getX();
                    lastY = e.getY();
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
    static class CubeRenderer implements GLSurfaceView.Renderer {

        volatile float yaw = 30f;
        volatile float pitch = 20f;

        private static final String VERT =
                "uniform mat4 uMvp;\n" +
                "uniform mat4 uModel;\n" +
                "attribute vec3 aPos;\n" +
                "attribute vec3 aNor;\n" +
                "attribute vec3 aCol;\n" +
                "varying vec3 vCol;\n" +
                "varying float vLight;\n" +
                "void main() {\n" +
                "  gl_Position = uMvp * vec4(aPos, 1.0);\n" +
                "  vec3 n = normalize((uModel * vec4(aNor, 0.0)).xyz);\n" +
                "  vLight = max(dot(n, normalize(vec3(0.4, 0.8, 0.6))), 0.0);\n" +
                "  vCol = aCol;\n" +
                "}\n";

        private static final String FRAG =
                "precision mediump float;\n" +
                "varying vec3 vCol;\n" +
                "varying float vLight;\n" +
                "void main() {\n" +
                "  gl_FragColor = vec4(vCol * (0.35 + 0.65 * vLight), 1.0);\n" +
                "}\n";

        private FloatBuffer vertexBuf;
        private ShortBuffer indexBuf;
        private int program;
        private int locMvp, locModel, locPos, locNor, locCol;

        private final float[] proj = new float[16];
        private final float[] view = new float[16];
        private final float[] model = new float[16];
        private final float[] vp = new float[16];
        private final float[] mvp = new float[16];

        private float autoSpin = 0f;

        CubeRenderer() {
            buildCube();
        }

        /** Monta um cubo de lado 1 com 6 faces de cores diferentes (posicao, normal, cor). */
        private void buildCube() {
            float[][] nor = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
            float[][] u = {{1, 0, 0}, {-1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {1, 0, 0}};
            float[][] v = {{0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
            float[][] col = {
                    {0.90f, 0.35f, 0.30f}, {0.95f, 0.75f, 0.25f}, {0.35f, 0.70f, 0.40f},
                    {0.30f, 0.55f, 0.90f}, {0.75f, 0.45f, 0.85f}, {0.85f, 0.85f, 0.85f}};
            int[][] st = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

            float[] verts = new float[6 * 4 * 9];
            short[] idx = new short[6 * 6];
            int vi = 0, ii = 0;
            for (int f = 0; f < 6; f++) {
                int base = f * 4;
                for (int k = 0; k < 4; k++) {
                    for (int a = 0; a < 3; a++) {
                        verts[vi++] = nor[f][a] * 0.5f + st[k][0] * u[f][a] * 0.5f + st[k][1] * v[f][a] * 0.5f;
                    }
                    verts[vi++] = nor[f][0];
                    verts[vi++] = nor[f][1];
                    verts[vi++] = nor[f][2];
                    verts[vi++] = col[f][0];
                    verts[vi++] = col[f][1];
                    verts[vi++] = col[f][2];
                }
                idx[ii++] = (short) (base);
                idx[ii++] = (short) (base + 1);
                idx[ii++] = (short) (base + 2);
                idx[ii++] = (short) (base);
                idx[ii++] = (short) (base + 2);
                idx[ii++] = (short) (base + 3);
            }
            vertexBuf = ByteBuffer.allocateDirect(verts.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            vertexBuf.put(verts).position(0);
            indexBuf = ByteBuffer.allocateDirect(idx.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
            indexBuf.put(idx).position(0);
        }

        private static int compile(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            return s;
        }

        @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
            GLES20.glClearColor(0.82f, 0.90f, 0.96f, 1f);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            GLES20.glEnable(GLES20.GL_CULL_FACE);

            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, VERT));
            GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, FRAG));
            GLES20.glLinkProgram(program);

            locMvp = GLES20.glGetUniformLocation(program, "uMvp");
            locModel = GLES20.glGetUniformLocation(program, "uModel");
            locPos = GLES20.glGetAttribLocation(program, "aPos");
            locNor = GLES20.glGetAttribLocation(program, "aNor");
            locCol = GLES20.glGetAttribLocation(program, "aCol");
        }

        @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
            GLES20.glViewport(0, 0, w, h);
            float aspect = (float) w / (float) Math.max(h, 1);
            Matrix.perspectiveM(proj, 0, 50f, aspect, 0.1f, 100f);
        }

        @Override public void onDrawFrame(GL10 gl) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

            autoSpin += 0.6f;
            Matrix.setLookAtM(view, 0, 0f, 0f, 3f, 0f, 0f, 0f, 0f, 1f, 0f);
            Matrix.setIdentityM(model, 0);
            Matrix.rotateM(model, 0, pitch, 1f, 0f, 0f);
            Matrix.rotateM(model, 0, yaw + autoSpin, 0f, 1f, 0f);
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

            GLES20.glUseProgram(program);
            GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0);
            GLES20.glUniformMatrix4fv(locModel, 1, false, model, 0);

            final int stride = 9 * 4;
            vertexBuf.position(0);
            GLES20.glVertexAttribPointer(locPos, 3, GLES20.GL_FLOAT, false, stride, vertexBuf);
            GLES20.glEnableVertexAttribArray(locPos);
            vertexBuf.position(3);
            GLES20.glVertexAttribPointer(locNor, 3, GLES20.GL_FLOAT, false, stride, vertexBuf);
            GLES20.glEnableVertexAttribArray(locNor);
            vertexBuf.position(6);
            GLES20.glVertexAttribPointer(locCol, 3, GLES20.GL_FLOAT, false, stride, vertexBuf);
            GLES20.glEnableVertexAttribArray(locCol);

            GLES20.glDrawElements(GLES20.GL_TRIANGLES, 36, GLES20.GL_UNSIGNED_SHORT, indexBuf);

            GLES20.glDisableVertexAttribArray(locPos);
            GLES20.glDisableVertexAttribArray(locNor);
            GLES20.glDisableVertexAttribArray(locCol);
        }
    }
}
