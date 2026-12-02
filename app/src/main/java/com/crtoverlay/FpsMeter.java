package com.crtoverlay;

import android.os.Debug;
import android.util.Log;

import java.util.Locale;

/**
 * Contador de FPS usado igual nos dois renderizadores.
 * begin()/end() ficam em volta de UM quadro. Mede: FPS (a cada 1 s), o pior FPS desde que
 * zerou, o tempo de CPU gasto por quadro e a RAM do app.
 * Obs.: o Android trava em ~60 FPS (vsync); por isso o "CPU ms" e o botao de carga contam muito.
 */
final class FpsMeter {

    private long t0, winStart;
    private int frames, windows;
    private long cpuNs;
    private float minFps = 1e9f;
    private volatile String label = "";
    private volatile int tris = 0;
    private volatile String text = "medindo...";

    void setInfo(String label, int tris) {
        this.label = label;
        this.tris = tris;
    }

    void reset() {
        minFps = 1e9f;
        windows = 0;
        frames = 0;
        cpuNs = 0;
        winStart = 0;
    }

    void begin() {
        t0 = System.nanoTime();
        if (winStart == 0) winStart = t0;
    }

    void end() {
        long now = System.nanoTime();
        cpuNs += now - t0;
        frames++;
        long win = now - winStart;
        if (win >= 1000000000L) {
            float fps = frames * 1e9f / win;
            float cpu = cpuNs / 1e6f / frames;
            windows++;
            if (windows > 2 && fps < minFps) minFps = fps;
            long ram = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
                    + Debug.getNativeHeapAllocatedSize()) / (1024 * 1024);
            float shownMin = minFps > 1e8f ? fps : minFps;
            text = String.format(Locale.US, "%s\nFPS %.0f  (pior %.0f)\nCPU %.1f ms/quadro\nRAM %d MB  |  %.1f mil tri",
                    label, fps, shownMin, cpu, ram, tris / 1000f);
            Log.i("RoomFPS", label + " fps=" + fps + " pior=" + shownMin + " cpu_ms=" + cpu + " ram_mb=" + ram);
            frames = 0;
            cpuNs = 0;
            winStart = now;
        }
    }

    String text() {
        return text;
    }
}
