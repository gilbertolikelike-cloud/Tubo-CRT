package com.crtoverlay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.text.Html;
import android.util.Xml;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.xmlpull.v1.XmlPullParser;

/**
 * Leitor de EPUB (livros digitais) e de texto (.txt / .html). Sem internet: o conteúdo sai de dentro do próprio arquivo.
 * Tocar nas laterais passa a tela; no meio mostra/esconde a barra. A leitura em voz alta usa o texto de verdade (sem OCR).
 */
public class EpubActivity extends Activity {
    private static final String HOST = "epub.local";
    private SharedPreferences sp;
    private float dens;
    private WebView web;
    private LinearLayout bar, root;
    private HorizontalScrollView barScroll;
    private TextView info;
    private Button readBtn;
    private Uri uri;
    private String key = "", title = "";
    private boolean isText;
    private ParcelFileDescriptor pfd;
    private ZipFile zf;
    private final Map<String, String> lower = new HashMap<>();
    private final List<String> spine = new ArrayList<>();
    private final List<String> textRaw = new ArrayList<>();
    private int chapter, theme, zoom = 120;
    private float restoreFrac = -1f;
    private ReadAloud readAloud;
    private boolean destroyed;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("crt", MODE_PRIVATE);
        dens = getResources().getDisplayMetrics().density;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        uri = Uri.parse(getIntent().getStringExtra("uri"));
        String name = getIntent().getStringExtra("name");
        title = name == null ? "Livro" : name;
        isText = getIntent().getIntExtra("kind", 2) == 3;
        key = String.valueOf(uri.toString().hashCode());
        theme = sp.getInt("epub_theme", 1);
        zoom = sp.getInt("epub_zoom", 120);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0A0604);
        web = new TapWebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(false);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setBlockNetworkLoads(true);
        ws.setBuiltInZoomControls(true);                 // pinça com os dedos
        ws.setDisplayZoomControls(false);
        ws.setTextZoom(zoom);
        web.setBackgroundColor(0xFF0A0604);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return serve(r.getUrl()); }

            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!HOST.equals(u.getHost())) return true;           // links para fora: bloqueados
                String p = Uri.decode(u.getPath() == null ? "" : u.getPath());
                if (p.startsWith("/")) p = p.substring(1);
                int idx = spine.indexOf(p);
                if (idx >= 0) { chapter = idx; updateInfo(); }
                return false;
            }

            @Override public void onPageFinished(WebView v, String url) { applyScroll(); }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        Toast.makeText(this, "Abrindo o livro…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String err = null;
            try {
                if (isText) openText(); else openEpub();
                if (count() == 0) err = "Não achei texto neste livro.";
            } catch (Exception e) {
                err = "Não consegui abrir este livro (" + e.getClass().getSimpleName() + ").";
            }
            final String fe = err;
            runOnUiThread(() -> {
                if (destroyed) return;
                if (fe != null) { Toast.makeText(this, fe, Toast.LENGTH_LONG).show(); finish(); return; }
                chapter = Math.max(0, Math.min(count() - 1, sp.getInt("epub_ch_" + key, 0)));
                restoreFrac = sp.getFloat("epub_fr_" + key, 0f);
                buildBar();
                showChapter(chapter);
            });
        }).start();
    }

    // ---------- abrir o arquivo ----------
    private int count() { return isText ? textRaw.size() : spine.size(); }

    private void openEpub() throws Exception {
        pfd = getContentResolver().openFileDescriptor(uri, "r");
        try {
            zf = new ZipFile(new File("/proc/self/fd/" + pfd.getFd()));
        } catch (IOException e) {                                   // alguns provedores não deixam: usa uma cópia temporária
            File tmp = new File(getCacheDir(), "epub_tmp.epub");
            try (InputStream in = getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            zf = new ZipFile(tmp);
        }
        Enumeration<? extends ZipEntry> en = zf.entries();
        while (en.hasMoreElements()) {
            String n = en.nextElement().getName();
            lower.put(n.toLowerCase(Locale.ROOT), n);
        }
        byte[] cont = readEntry("META-INF/container.xml");
        if (cont == null) throw new IOException("sem container.xml");
        String opfPath = null;
        XmlPullParser xp = Xml.newPullParser();
        xp.setInput(new ByteArrayInputStream(cont), "UTF-8");
        for (int ev = xp.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = xp.next()) {
            if (ev == XmlPullParser.START_TAG && "rootfile".equals(xp.getName())) { opfPath = xp.getAttributeValue(null, "full-path"); break; }
        }
        if (opfPath == null) throw new IOException("sem opf");
        byte[] opf = readEntry(opfPath);
        if (opf == null) throw new IOException("opf vazio");
        String dir = opfPath.contains("/") ? opfPath.substring(0, opfPath.lastIndexOf('/') + 1) : "";
        Map<String, String> manifest = new HashMap<>();
        List<String> idrefs = new ArrayList<>();
        boolean inTitle = false;
        xp = Xml.newPullParser();
        xp.setInput(new ByteArrayInputStream(opf), "UTF-8");
        for (int ev = xp.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = xp.next()) {
            if (ev == XmlPullParser.START_TAG) {
                String tn = xp.getName();
                if ("item".equals(tn)) manifest.put(xp.getAttributeValue(null, "id"), xp.getAttributeValue(null, "href"));
                else if ("itemref".equals(tn)) idrefs.add(xp.getAttributeValue(null, "idref"));
                else if (tn.endsWith("title")) inTitle = true;
            } else if (ev == XmlPullParser.TEXT && inTitle) {
                String t = xp.getText().trim();
                if (!t.isEmpty()) { title = t; }
                inTitle = false;
            } else if (ev == XmlPullParser.END_TAG) {
                inTitle = false;
            }
        }
        for (String id : idrefs) {
            String href = manifest.get(id);
            if (href == null) continue;
            int hash = href.indexOf('#');
            if (hash >= 0) href = href.substring(0, hash);
            spine.add(normalize(dir + Uri.decode(href)));
        }
    }

    private void openText() throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        }
        byte[] data = bo.toByteArray();
        String s = new String(data, StandardCharsets.UTF_8);
        int bad = 0;
        for (int i = 0; i < Math.min(s.length(), 20000); i++) if (s.charAt(i) == '\uFFFD') bad++;
        if (bad > 5) s = new String(data, StandardCharsets.ISO_8859_1);          // arquivos antigos em Latin-1
        // capítulos de ~20 mil letras, cortando no fim de um parágrafo
        while (s.length() > 24000) {
            int cut = s.lastIndexOf("\n\n", 20000);
            if (cut < 8000) cut = s.lastIndexOf('\n', 20000);
            if (cut < 8000) cut = 20000;
            textRaw.add(s.substring(0, cut));
            s = s.substring(cut).trim();
        }
        if (!s.isEmpty()) textRaw.add(s);
    }

    private String normalize(String p) {
        List<String> out = new ArrayList<>();
        for (String part : p.split("/")) {
            if (part.isEmpty() || ".".equals(part)) continue;
            if ("..".equals(part)) { if (!out.isEmpty()) out.remove(out.size() - 1); } else out.add(part);
        }
        return android.text.TextUtils.join("/", out);
    }

    private byte[] readEntry(String path) {
        if (zf == null) return null;
        ZipEntry e = zf.getEntry(path);
        if (e == null) {
            String real = lower.get(path.toLowerCase(Locale.ROOT));
            if (real != null) e = zf.getEntry(real);
        }
        if (e == null) return null;
        try (InputStream in = zf.getInputStream(e)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[1 << 15];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        } catch (IOException ex) {
            return null;
        }
    }

    // ---------- entregar o conteúdo ao WebView (sem rede) ----------
    private WebResourceResponse serve(Uri u) {
        if (!HOST.equals(u.getHost())) return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
        String p = Uri.decode(u.getPath() == null ? "" : u.getPath());
        if (p.startsWith("/")) p = p.substring(1);
        if (isText && p.startsWith("t/")) {
            int idx = 0;
            try { idx = Integer.parseInt(p.substring(2).replace(".html", "")); } catch (NumberFormatException ignored) { /* 0 */ }
            String raw = idx >= 0 && idx < textRaw.size() ? textRaw.get(idx) : "";
            String html = "<html><head></head><body><div style=\"white-space:pre-wrap\">" + Html.escapeHtml(raw) + "</div></body></html>";
            return new WebResourceResponse("text/html", "UTF-8", new ByteArrayInputStream(inject(html).getBytes(StandardCharsets.UTF_8)));
        }
        byte[] data = readEntry(p);
        if (data == null) return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", new HashMap<>(), new ByteArrayInputStream(new byte[0]));
        String l = p.toLowerCase(Locale.ROOT);
        if (l.endsWith(".xhtml") || l.endsWith(".html") || l.endsWith(".htm") || l.endsWith(".xml")) {
            return new WebResourceResponse("text/html", "UTF-8", new ByteArrayInputStream(inject(new String(data, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8)));
        }
        String mime = l.endsWith(".css") ? "text/css" : l.endsWith(".png") ? "image/png" : (l.endsWith(".jpg") || l.endsWith(".jpeg")) ? "image/jpeg"
                : l.endsWith(".gif") ? "image/gif" : l.endsWith(".svg") ? "image/svg+xml" : l.endsWith(".webp") ? "image/webp"
                : l.endsWith(".ttf") ? "font/ttf" : l.endsWith(".otf") ? "font/otf" : l.endsWith(".woff") ? "font/woff" : "application/octet-stream";
        return new WebResourceResponse(mime, null, new ByteArrayInputStream(data));
    }

    private static final String[] BG = {"#ffffff", "#f3e7c9", "#101010"};
    private static final String[] FG = {"#111111", "#3b2f1e", "#d8d0bc"};

    /** Põe as cores (normal, papel creme, noturno) e as margens de leitura por cima do estilo do livro. */
    private String inject(String html) {
        String css = "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><style>"
                + "html,body{background:" + BG[theme] + " !important;color:" + FG[theme] + " !important;}"
                + "body{margin:0 auto !important;max-width:46em;padding:1em 1.1em 4em 1.1em !important;line-height:1.55 !important;}"
                + "p,div,span,li,td,h1,h2,h3,h4,h5,h6,blockquote{color:" + FG[theme] + " !important;}"
                + "a{color:inherit !important;}img,svg{max-width:100% !important;height:auto !important;}</style>";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)<head[^>]*>").matcher(html);
        if (m.find()) return html.substring(0, m.end()) + css + html.substring(m.end());
        return "<head>" + css + "</head>" + html;
    }

    // ---------- navegação ----------
    private void showChapter(int i) {
        chapter = Math.max(0, Math.min(count() - 1, i));
        String url = isText ? "https://" + HOST + "/t/" + chapter + ".html" : "https://" + HOST + "/" + Uri.encode(spine.get(chapter), "/");
        web.loadUrl(url);
        updateInfo();
    }

    private void nextChapter() {
        if (chapter + 1 >= count()) { Toast.makeText(this, "Fim do livro.", Toast.LENGTH_SHORT).show(); return; }
        restoreFrac = 0f;
        showChapter(chapter + 1);
    }

    private void prevChapter(boolean toEnd) {
        if (chapter <= 0) return;
        restoreFrac = toEnd ? 1f : 0f;
        showChapter(chapter - 1);
    }

    private void applyScroll() {
        web.postDelayed(() -> {
            if (restoreFrac >= 0f) {
                int range = Math.max(0, (int) (web.getContentHeight() * web.getScale()) - web.getHeight());
                web.scrollTo(0, Math.round(restoreFrac * range));
                restoreFrac = -1f;
            }
        }, 250);
    }

    private void updateInfo() {
        if (info != null) info.setText("Capítulo " + (chapter + 1) + " de " + count());
    }

    private void saveProgress() {
        if (web == null || count() == 0) return;
        int range = Math.max(1, (int) (web.getContentHeight() * web.getScale()) - web.getHeight());
        float fr = Math.max(0f, Math.min(1f, web.getScrollY() / (float) range));
        sp.edit().putInt("epub_ch_" + key, chapter).putFloat("epub_fr_" + key, fr).putInt("epub_n_" + key, count()).apply();
    }

    @Override protected void onPause() {
        saveProgress();
        super.onPause();
    }

    @Override protected void onDestroy() {
        destroyed = true;
        if (readAloud != null) { readAloud.shutdown(); readAloud = null; }
        try { if (zf != null) zf.close(); } catch (IOException ignored) { /* já fechado */ }
        try { if (pfd != null) pfd.close(); } catch (IOException ignored) { /* já fechado */ }
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }

    // ---------- barra ----------
    private int dp(float v) { return Math.round(v * dens); }

    private View ibtn(String icon, String fallback, View.OnClickListener l) {
        Bitmap bm = Icons.get(this, icon);
        if (bm == null) return tbtn(fallback, l);
        ImageButton ib = new ImageButton(this);
        ib.setBackground(null);
        ib.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ib.setImageBitmap(bm);
        ib.setPadding(dp(2), dp(2), dp(2), dp(2));
        ib.setOnClickListener(l);
        ib.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        return ib;
    }

    private Button tbtn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(0xFFFFE9B0);
        b.setOnClickListener(l);
        return b;
    }

    private void buildBar() {
        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xFF1A0F08);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.addView(ibtn("anterior", "◀", v -> prevChapter(false)));
        info = new TextView(this);
        info.setTextSize(17);
        info.setTextColor(0xFFFFFFFF);
        info.setGravity(Gravity.CENTER);
        info.setTypeface(null, android.graphics.Typeface.BOLD);
        info.setMinWidth(dp(190));
        info.setOnClickListener(v -> askChapter());
        bar.addView(info);
        bar.addView(ibtn("proximo", "▶", v -> nextChapter()));
        bar.addView(ibtn("fonte_menos", "A−", v -> setZoom(zoom - 15)));
        bar.addView(ibtn("fonte_mais", "A+", v -> setZoom(zoom + 15)));
        bar.addView(ibtn("lupa", "Zoom", v -> setZoom(zoom < 140 ? 170 : zoom < 200 ? 230 : 110)));
        bar.addView(ibtn("opcoes", "Cor", v -> {                    // normal, papel creme, noturno
            theme = (theme + 1) % 3;
            sp.edit().putInt("epub_theme", theme).apply();
            restoreFrac = currentFrac();
            web.reload();
        }));
        readBtn = tbtn("🔊 Ler", null);
        readBtn.setOnClickListener(v -> {
            if (readAloud == null) return;
            if (readAloud.isRunning()) readAloud.stop(); else { readAloud.start(); readBtn.setText("⏹ Parar"); }
        });
        bar.addView(readBtn);
        final Button speed = tbtn("Voz 1x", null);
        speed.setOnClickListener(v -> { if (readAloud != null) speed.setText("Voz " + readAloud.nextRate() + "x"); });
        bar.addView(speed);
        bar.addView(ibtn("estante", "Estante", v -> finish()));
        barScroll = new HorizontalScrollView(this);
        barScroll.setBackgroundColor(0xFF1A0F08);
        barScroll.addView(bar);
        root.addView(barScroll, new LinearLayout.LayoutParams(-1, -2));
        readAloud = new ReadAloud(this, new ReadAloud.Host() {
            @Override public void grab(int page, int width, Consumer<Bitmap> cb) { cb.accept(null); }

            @Override public int pageCount() { return count(); }

            @Override public int currentPage() { return chapter; }

            @Override public void showPage(int page) { restoreFrac = 0f; showChapter(page); }

            @Override public String directText(int page) { return chapterText(page); }

            @Override public void status(String text) { Toast.makeText(EpubActivity.this, text, Toast.LENGTH_SHORT).show(); }

            @Override public void stopped() { if (readBtn != null) readBtn.setText("🔊 Ler"); }
        });
    }

    private float currentFrac() {
        int range = Math.max(1, (int) (web.getContentHeight() * web.getScale()) - web.getHeight());
        return Math.max(0f, Math.min(1f, web.getScrollY() / (float) range));
    }

    private void setZoom(int z) {
        zoom = Math.max(70, Math.min(320, z));
        web.getSettings().setTextZoom(zoom);
        sp.edit().putInt("epub_zoom", zoom).apply();
    }

    private void askChapter() {
        final EditText et = new EditText(this);
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        et.setHint("1 a " + count());
        new AlertDialog.Builder(this).setTitle("Ir para o capítulo").setView(et)
                .setPositiveButton("Ir", (d, w) -> {
                    try { restoreFrac = 0f; showChapter(Integer.parseInt(et.getText().toString().trim()) - 1); } catch (NumberFormatException ignored) { /* vazio */ }
                }).setNegativeButton("Cancelar", null).show();
    }

    private String chapterText(int p) {
        if (p < 0 || p >= count()) return "";
        if (isText) return textRaw.get(p);
        byte[] b = readEntry(spine.get(p));
        if (b == null) return "";
        String h = new String(b, StandardCharsets.UTF_8).replaceAll("(?is)<head.*?</head>", " ").replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ");
        return Html.fromHtml(h, Html.FROM_HTML_MODE_LEGACY).toString();
    }

    // ---------- toques: laterais passam a tela, o meio mostra/esconde a barra ----------
    private void pageForward() { if (!web.pageDown(false)) nextChapter(); }

    private void pageBack() { if (!web.pageUp(false)) prevChapter(true); }

    private void toggleBar() { if (barScroll != null) barScroll.setVisibility(barScroll.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); }

    private final class TapWebView extends WebView {
        private final GestureDetector gd;

        TapWebView(Context c) {
            super(c);
            gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onSingleTapUp(MotionEvent e) {
                    float x = e.getX() / Math.max(1, getWidth());
                    if (x < 0.22f) pageBack(); else if (x > 0.78f) pageForward(); else toggleBar();
                    return false;
                }
            });
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            gd.onTouchEvent(e);
            return super.onTouchEvent(e);
        }
    }
}
