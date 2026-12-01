package com.crtoverlay;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Lê o livro em voz alta: página -> OCR (ML Kit, no celular) -> voz -> próxima página.
 * Hoje usa a voz do Android; depois a voz Piper do Gilberto entra no lugar de TextToSpeech.
 */
final class ReadAloud {
    interface Host {
        void grab(int page, int width, Consumer<Bitmap> cb);   // renderiza a página (thread própria) e devolve na principal
        int pageCount();
        int currentPage();                                      // 0 = primeira
        void showPage(int page);                                // o livro mostra essa página
        void status(String text);
        void stopped();                                         // terminou ou parou

        /** Texto da página/capítulo quando o livro já tem texto (EPUB, TXT). null = precisa de OCR. */
        default String directText(int page) { return null; }
    }

    private static final float[] RATES = {1f, 1.25f, 1.5f, 0.85f};
    private final Context ctx;
    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private boolean ttsReady, running;
    private TextRecognizer rec;
    private final Map<Integer, String> texts = new HashMap<>();
    private final Map<Integer, List<Consumer<String>>> waiting = new HashMap<>();
    private final Set<Integer> loading = new HashSet<>();
    private int page, rateIdx;

    ReadAloud(Context ctx, Host host) {
        this.ctx = ctx.getApplicationContext();
        this.host = host;
    }

    boolean isRunning() { return running; }

    /** Troca a velocidade da voz e devolve o texto para mostrar no botão ("1.25"). */
    String nextRate() {
        rateIdx = (rateIdx + 1) % RATES.length;
        if (tts != null) tts.setSpeechRate(RATES[rateIdx]);
        return String.valueOf(RATES[rateIdx]);
    }

    void start() {
        if (running) return;
        running = true;
        page = Math.max(0, host.currentPage());
        host.status("Preparando a voz…");
        if (tts == null) initTts(0); else readPage();
    }

    // O Samsung A9 do Gilberto tem como voz padrão a "Samsung TTS", que NÃO está instalada, então o Android dizia que não havia voz.
    // Tenta a padrão, depois a do Google, depois qualquer outra voz instalada.
    private static final String[] ENGINES = {null, "com.google.android.tts"};

    private void initTts(final int attempt) {
        final String engine = attempt < ENGINES.length ? ENGINES[attempt] : null;
        final TextToSpeech.OnInitListener l = st -> main.post(() -> {
            if (!running) return;
            if (st == TextToSpeech.SUCCESS) {
                ttsReady = true;
                setup();
                readPage();
                return;
            }
            TextToSpeech old = tts;
            tts = null;
            String other = null;
            if (attempt + 1 >= ENGINES.length && old != null) {          // últimas tentativas: qualquer voz instalada
                for (TextToSpeech.EngineInfo ei : old.getEngines()) {
                    if (!"com.samsung.SMT".equals(ei.name) && !"com.google.android.tts".equals(ei.name)) { other = ei.name; break; }
                }
            }
            if (old != null) old.shutdown();
            if (attempt + 1 < ENGINES.length) initTts(attempt + 1);
            else if (other != null && attempt + 1 == ENGINES.length) initWith(other);
            else finish("Não achei nenhuma voz de leitura que funcione neste aparelho. Instale os \"Serviços de fala do Google\" ou espere a voz do app.");
        });
        tts = engine == null ? new TextToSpeech(ctx, l) : new TextToSpeech(ctx, l, engine);
    }

    private void initWith(String engine) {
        tts = new TextToSpeech(ctx, st -> main.post(() -> {
            if (!running) return;
            if (st == TextToSpeech.SUCCESS) { ttsReady = true; setup(); readPage(); }
            else finish("Não achei nenhuma voz de leitura que funcione neste aparelho.");
        }), engine);
    }

    private void setup() {
        int r = tts.setLanguage(new Locale("pt", "BR"));
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.getDefault());
            if (r == TextToSpeech.LANG_MISSING_DATA) {                        // falta baixar a voz em português
                host.status("Falta baixar a voz em português do Google (precisa de internet uma vez).");
                try {
                    ctx.startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (RuntimeException ignored) { /* sem tela de instalação */ }
            }
        }
        tts.setSpeechRate(RATES[rateIdx]);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }

            @Override public void onDone(String id) { done(id); }

            @Override public void onError(String id) { done(id); }
        });
    }

    private void done(String id) {
        if (id == null || !id.endsWith("_last")) return;
        main.post(() -> {
            if (!running || !id.startsWith("p" + page + "_")) return;
            page++;
            readPage();
        });
    }

    private void readPage() {
        if (!running) return;
        if (page >= host.pageCount()) { finish("Fim do livro."); return; }
        host.showPage(page);
        final int p = page;
        ocr(p, text -> {
            if (!running || p != page) return;
            if (text == null || text.trim().isEmpty()) {   // página sem texto (capa, figura): passa para a próxima
                page++;
                readPage();
                return;
            }
            speak(text, p);
            prefetch(p + 1);                              // já lê a próxima enquanto a voz fala esta
        });
    }

    private void speak(String text, int p) {
        List<String> chunks = new ArrayList<>();
        int max = Math.max(500, Math.min(3000, TextToSpeech.getMaxSpeechInputLength() - 100));
        String rest = text;
        while (rest.length() > max) {
            int cut = Math.max(rest.lastIndexOf(". ", max), rest.lastIndexOf("? ", max));
            if (cut < max / 3) cut = rest.lastIndexOf(' ', max);
            if (cut <= 0) cut = max;
            chunks.add(rest.substring(0, cut + 1).trim());
            rest = rest.substring(cut + 1).trim();
        }
        if (!rest.isEmpty()) chunks.add(rest);
        for (int i = 0; i < chunks.size(); i++) {
            String id = "p" + p + "_" + (i == chunks.size() - 1 ? "last" : String.valueOf(i));
            tts.speak(chunks.get(i), TextToSpeech.QUEUE_ADD, null, id);
        }
    }

    private void prefetch(int p) {
        if (p < host.pageCount() && !texts.containsKey(p)) ocr(p, t -> { });
    }

    private void ocr(final int p, Consumer<String> cb) {
        String have = texts.get(p);
        if (have != null) { cb.accept(have); return; }
        String direct = host.directText(p);
        if (direct != null) {
            String c = clean(direct);
            texts.put(p, c);
            cb.accept(c);
            return;
        }
        List<Consumer<String>> list = waiting.get(p);
        if (list == null) { list = new ArrayList<>(); waiting.put(p, list); }
        list.add(cb);
        if (!loading.add(p)) return;
        if (rec == null) rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        host.grab(p, 1600, bmp -> {
            if (bmp == null) { deliver(p, ""); return; }
            rec.process(InputImage.fromBitmap(bmp, 0))
                    .addOnSuccessListener(t -> deliver(p, clean(t.getText())))
                    .addOnFailureListener(e -> deliver(p, ""));
        });
    }

    private void deliver(int p, String text) {
        texts.put(p, text);
        loading.remove(p);
        List<Consumer<String>> list = waiting.remove(p);
        if (list != null) for (Consumer<String> c : list) c.accept(text);
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace("-\n", "").replace('\n', ' ').replaceAll("\\s+", " ").trim();
    }

    private void finish(String msg) {
        running = false;
        if (tts != null) tts.stop();
        host.status(msg);
        host.stopped();
    }

    void stop() { finish("Leitura parada."); }

    void shutdown() {
        running = false;
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        if (rec != null) { rec.close(); rec = null; }
    }
}
