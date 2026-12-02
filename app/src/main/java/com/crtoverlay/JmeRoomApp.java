package com.crtoverlay;

import android.app.Activity;
import android.graphics.Bitmap;
import android.util.Log;
import android.widget.Toast;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.AppState;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Mesma cena do .bbmodel, desenhada pelo jMonkeyEngine.
 * Os meshes e materiais sao compartilhados; cada "copia" (botao Carga) e uma arvore de Nodes nova.
 */
public class JmeRoomApp extends SimpleApplication {

    private static final class Inst {
        final Node root = new Node("inst");
        Node[] nodes;
    }

    private BbScene scene;
    private Material[] mats;
    private Mesh[] staticMeshes;
    private int[] staticTex;
    private Mesh[][] dynMeshes;

    private final List<Inst> insts = new ArrayList<>();
    private int builtCopies = 0;
    private boolean ready = false;
    private long startNs;

    private Quaternion[] qs;
    private Vector3f[] ts;
    private Vector3f[] ss;
    private final float[] rot = new float[3];
    private final float[] pos = new float[3];
    private final float[] scl = new float[3];
    private final Quaternion qx = new Quaternion();
    private final Quaternion qy = new Quaternion();
    private final Quaternion qz = new Quaternion();
    private final Quaternion qTmp = new Quaternion();
    private final Vector3f vTmp = new Vector3f();
    private final Vector3f vTmp2 = new Vector3f();
    private final float[] eye = new float[3];
    private final Vector3f eyeV = new Vector3f();
    private final Vector3f targetV = new Vector3f();

    public JmeRoomApp() {
        super(new AppState[0]);   // sem camera livre, sem teclas de debug, sem estatisticas na tela
    }

    @Override public void simpleInitApp() {
        try {
            Activity act = JmeRoomActivity.current;
            if (act == null) throw new RuntimeException("activity nao encontrada");
            scene = BbScene.load(act, RoomActivity.MODEL_ASSET);

            viewPort.setBackgroundColor(new ColorRGBA(0.82f, 0.90f, 0.96f, 1f));
            cam.setFrustumPerspective(OrbitCam.FOV, (float) cam.getWidth() / (float) cam.getHeight(),
                    OrbitCam.NEAR, OrbitCam.FAR);
            targetV.set(OrbitCam.I.tx, OrbitCam.I.ty, OrbitCam.I.tz);

            AmbientLight amb = new AmbientLight(new ColorRGBA(0.45f, 0.45f, 0.45f, 1f));
            rootNode.addLight(amb);
            DirectionalLight sun = new DirectionalLight();
            sun.setDirection(new Vector3f(-0.4f, -0.8f, -0.6f).normalizeLocal());
            sun.setColor(new ColorRGBA(0.55f, 0.55f, 0.55f, 1f));
            rootNode.addLight(sun);

            int nTex = scene.textures.size();
            mats = new Material[nTex];
            for (int i = 0; i < nTex; i++) {
                Bitmap bmp = scene.textures.get(i);
                mats[i] = makeMaterial(makeTexture(bmp));
                bmp.recycle();
            }

            staticMeshes = new Mesh[scene.staticBatches.size()];
            staticTex = new int[staticMeshes.length];
            for (int i = 0; i < staticMeshes.length; i++) {
                BbScene.Batch b = scene.staticBatches.get(i);
                staticMeshes[i] = buildMesh(b);
                staticTex[i] = b.texture;
            }

            int n = scene.groups.size();
            dynMeshes = new Mesh[n][];
            qs = new Quaternion[n];
            ts = new Vector3f[n];
            ss = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                BbScene.Group g = scene.groups.get(i);
                qs[i] = new Quaternion();
                ts[i] = new Vector3f();
                ss[i] = new Vector3f(1f, 1f, 1f);
                if (!g.dynamic || g.batches == null) continue;
                Mesh[] arr = new Mesh[nTex];
                boolean any = false;
                for (int t = 0; t < nTex; t++) {
                    BbScene.Batch b = g.batches[t];
                    if (b != null && b.floats > 0) {
                        arr[t] = buildMesh(b);
                        any = true;
                    }
                }
                if (any) dynMeshes[i] = arr;
            }

            startNs = System.nanoTime();
            ready = true;
            JmeRoomActivity.METER.reset();
            Log.i("JmeRoomApp", "cena carregada: " + scene.triangleCount + " triangulos");
        } catch (final Throwable t) {
            Log.e("JmeRoomApp", "erro ao carregar a cena", t);
            final Activity act = JmeRoomActivity.current;
            if (act != null) {
                final String msg = String.valueOf(t.getMessage());
                act.runOnUiThread(() -> Toast.makeText(act,
                        "Erro no jMonkey: " + msg, Toast.LENGTH_LONG).show());
            }
        }
    }

    // ------------------------------------------------------------------
    private Texture2D makeTexture(Bitmap bmp) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
        bmp.copyPixelsToBuffer(buf);
        buf.rewind();
        Image img = new Image(Image.Format.RGBA8, w, h, buf, ColorSpace.Linear);
        Texture2D t = new Texture2D(img);
        boolean big = w >= 512;
        t.setMagFilter(big ? Texture.MagFilter.Bilinear : Texture.MagFilter.Nearest);
        t.setMinFilter(big ? Texture.MinFilter.Trilinear : Texture.MinFilter.NearestNoMipMaps);
        t.setWrap(Texture.WrapMode.Repeat);
        return t;
    }

    private Material makeMaterial(Texture2D tex) {
        Material m = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        m.setTexture("DiffuseMap", tex);
        m.setBoolean("UseMaterialColors", true);
        m.setColor("Diffuse", ColorRGBA.White);
        m.setColor("Ambient", ColorRGBA.White);
        m.setColor("Specular", ColorRGBA.Black);
        m.setFloat("Shininess", 1f);
        m.setFloat("AlphaDiscardThreshold", 0.1f);
        m.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        return m;
    }

    private Mesh buildMesh(BbScene.Batch b) {
        int n = b.vertexCount();
        FloatBuffer p = BufferUtils.createFloatBuffer(n * 3);
        FloatBuffer nr = BufferUtils.createFloatBuffer(n * 3);
        FloatBuffer uv = BufferUtils.createFloatBuffer(n * 2);
        float[] d = b.data;
        for (int i = 0; i < n; i++) {
            int o = i * 8;
            p.put(d[o]).put(d[o + 1]).put(d[o + 2]);
            nr.put(d[o + 3]).put(d[o + 4]).put(d[o + 5]);
            uv.put(d[o + 6]).put(d[o + 7]);
        }
        p.flip();
        nr.flip();
        uv.flip();
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, p);
        m.setBuffer(VertexBuffer.Type.Normal, 3, nr);
        m.setBuffer(VertexBuffer.Type.TexCoord, 2, uv);
        m.setStatic();
        m.updateBound();
        m.updateCounts();
        return m;
    }

    private Inst buildInst(int copyIndex) {
        Inst in = new Inst();
        int n = scene.groups.size();
        in.nodes = new Node[n];
        for (int i = 0; i < staticMeshes.length; i++) {
            Geometry geo = new Geometry("s" + i, staticMeshes[i]);
            geo.setMaterial(mats[staticTex[i]]);
            in.root.attachChild(geo);
        }
        for (int i = 0; i < n; i++) {
            BbScene.Group g = scene.groups.get(i);
            if (!g.needsEval) continue;
            Node node = new Node(g.name);
            in.nodes[i] = node;
            Node parent = g.parent == null ? in.root : in.nodes[g.parent.index];
            parent.attachChild(node);
            Mesh[] arr = dynMeshes[i];
            if (arr != null) {
                for (int t = 0; t < arr.length; t++) {
                    if (arr[t] == null) continue;
                    Geometry geo = new Geometry(g.name + "_" + t, arr[t]);
                    geo.setMaterial(mats[t]);
                    node.attachChild(geo);
                }
            }
        }
        in.root.setLocalTranslation(copyIndex * 0.01f, 0f, 0f);
        return in;
    }

    private void syncCopies(int copies) {
        while (builtCopies < copies) {
            Inst in = buildInst(builtCopies);
            insts.add(in);
            rootNode.attachChild(in.root);
            builtCopies++;
        }
        while (builtCopies > copies) {
            Inst in = insts.remove(insts.size() - 1);
            rootNode.detachChild(in.root);
            builtCopies--;
        }
    }

    /** Calcula a pose UMA vez por grupo e aplica em todas as copias. */
    private void applyPose(float time) {
        List<BbScene.Group> gs = scene.groups;
        for (int i = 0; i < gs.size(); i++) {
            BbScene.Group g = gs.get(i);
            if (!g.animated) continue;
            g.pose(time, rot, pos, scl);
            qz.fromAngleAxis(rot[2] * FastMath.DEG_TO_RAD, Vector3f.UNIT_Z);
            qy.fromAngleAxis(rot[1] * FastMath.DEG_TO_RAD, Vector3f.UNIT_Y);
            qx.fromAngleAxis(rot[0] * FastMath.DEG_TO_RAD, Vector3f.UNIT_X);
            qz.mult(qy, qTmp);
            qTmp.mult(qx, qs[i]);
            vTmp.set(scl[0] * g.ox, scl[1] * g.oy, scl[2] * g.oz);
            qs[i].mult(vTmp, vTmp2);
            ts[i].set(g.ox + pos[0] - vTmp2.x, g.oy + pos[1] - vTmp2.y, g.oz + pos[2] - vTmp2.z);
            ss[i].set(scl[0], scl[1], scl[2]);
            for (int k = 0; k < insts.size(); k++) {
                Node n = insts.get(k).nodes[i];
                if (n == null) continue;
                n.setLocalTranslation(ts[i]);
                n.setLocalRotation(qs[i]);
                n.setLocalScale(ss[i]);
            }
        }
    }

    @Override public void simpleUpdate(float tpf) {
        if (!ready) return;
        int copies = HudOverlay.copies;
        if (copies != builtCopies) syncCopies(copies);
        JmeRoomActivity.METER.setInfo("jMonkeyEngine 3.9", scene.triangleCount * copies);

        double sec = (System.nanoTime() - startNs) / 1e9;
        applyPose((float) (sec % scene.length));

        OrbitCam.I.eye(eye);
        eyeV.set(eye[0], eye[1], eye[2]);
        cam.setLocation(eyeV);
        cam.lookAt(targetV, Vector3f.UNIT_Y);
    }

    /** Mede o quadro inteiro (atualizar + desenhar), igual ao onDrawFrame da versao nossa. */
    @Override public void update() {
        JmeRoomActivity.METER.begin();
        super.update();
        JmeRoomActivity.METER.end();
    }
}
