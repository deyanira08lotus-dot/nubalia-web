package com.nubalia.juego;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.OutputStream;
import java.util.Locale;

/** Abre el juego de la página oficial: así siempre está en la última versión. */
public class Principal extends Activity {
    static final String SITIO = "deyanira08lotus-dot.github.io";
    static final String JUEGO = "https://" + SITIO + "/nubalia-web/";
    WebView visor;
    TextToSpeech voz;
    volatile boolean vozLista;
    static volatile boolean viva;
    long atras;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        visor = new WebView(this);
        visor.setBackgroundColor(Color.parseColor("#33204f"));
        visor.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        setContentView(visor);
        WebSettings s = visor.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        visor.setWebChromeClient(new WebChromeClient());
        visor.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!r.isForMainFrame() || "https".equals(u.getScheme()) && SITIO.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) { }
                return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) v.loadDataWithBaseURL(null, SIN_RED, "text/html", "utf-8", null);
            }
        });
        visor.addJavascriptInterface(new Puente(), "NubaliaApp");
        voz = new TextToSpeech(this, estado -> {
            if (estado != TextToSpeech.SUCCESS || voz == null) return;
            for (Locale l : new Locale[]{new Locale("es", "MX"), new Locale("es", "US"), new Locale("es", "ES")})
                if (voz.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE) { vozLista = true; break; }
            voz.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { }
                @Override public void onDone(String id) { finVoz(); }
                @Override public void onError(String id) { finVoz(); }
            });
        });
        visor.loadUrl(JUEGO);
    }

    void finVoz() { runOnUiThread(() -> { if (visor != null) visor.evaluateJavascript("window.finVozApp&&finVozApp()", null); }); }

    @Override public void onBackPressed() {
        visor.evaluateJavascript("window.atrasApp?atrasApp():0", r -> {
            if ("1".equals(r) || visor == null) return;
            String u = visor.getUrl();
            if (u != null && u.endsWith("privacidad.html") && visor.canGoBack()) { visor.goBack(); return; }
            long t = System.currentTimeMillis();
            if (t - atras < 2500) { finish(); return; }
            atras = t;
            Toast.makeText(this, "Toca Atrás otra vez para salir", Toast.LENGTH_SHORT).show();
        });
    }

    @Override protected void onPause() { super.onPause(); viva = false; if (voz != null) voz.stop(); visor.onPause(); }
    @Override protected void onResume() { super.onResume(); viva = true; visor.onResume(); }
    @Override protected void onDestroy() {
        if (voz != null) voz.shutdown();
        WebView v = visor; visor = null;
        if (v != null) { setContentView(new android.view.View(this)); v.destroy(); }
        super.onDestroy();
    }

    boolean puedeAvisar() { return Build.VERSION.SDK_INT < 33 || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int q, String[] p, int[] g) {
        if (q == 7 && visor != null) visor.evaluateJavascript("window.permisoApp&&permisoApp(" + (puedeAvisar() ? 1 : 0) + ")", null);
    }

    /** Solo lo que el juego necesita: hablar, guardar una foto del juego y avisar. */
    class Puente {
        @JavascriptInterface public boolean habla(String texto, double ritmo, double tono, double volumen) {
            if (!vozLista || texto == null) return false;
            voz.setSpeechRate((float) Math.max(.5, Math.min(2, ritmo)));
            voz.setPitch((float) Math.max(.5, Math.min(2, tono)));
            Bundle p = new Bundle();
            p.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, (float) Math.max(0, Math.min(1, volumen)));
            return voz.speak(texto.length() > 400 ? texto.substring(0, 400) : texto, TextToSpeech.QUEUE_FLUSH, p, "n") == TextToSpeech.SUCCESS;
        }
        /** 1 = permitido, 0 = se está preguntando */
        @JavascriptInterface public int pideAvisos() {
            if (puedeAvisar()) return 1;
            runOnUiThread(() -> { if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7); });
            return 0;
        }
        /** Guarda la sesión solo en este celular para revisar mensajes con el juego cerrado. */
        @JavascriptInterface public boolean avisos(String uid, String renueva, String amigos) {
            if (uid == null || !uid.matches("[A-Za-z0-9]{6,60}") || renueva == null || renueva.length() < 20 || renueva.length() > 4000 || amigos == null || amigos.length() > 20000) return false;
            SharedPreferences d = Vigia.datos(Principal.this);
            boolean nuevo = !uid.equals(d.getString("uid", null));
            SharedPreferences.Editor e = d.edit().putString("uid", uid).putString("ren", renueva).putString("amigos", amigos);
            if (nuevo) e.putString("visto", "{}");
            e.apply();
            return Vigia.programa(Principal.this);
        }
        @JavascriptInterface public void avisosFuera() { Vigia.olvida(Principal.this); }
        @JavascriptInterface public void calla() { if (voz != null) voz.stop(); }
        @JavascriptInterface public boolean guardaFoto(String datos) {
            if (Build.VERSION.SDK_INT < 29 || datos == null || !datos.startsWith("data:image/png;base64,") || datos.length() > 8000000) return false;
            try {
                byte[] b = Base64.decode(datos.substring(22), Base64.DEFAULT);
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, "nubalia-" + System.currentTimeMillis() + ".png");
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nubalia");
                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) return false;
                try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(b); }
                return true;
            } catch (Exception e) { return false; }
        }
    }

    static final String SIN_RED = "<!DOCTYPE html><html lang='es'><meta name='viewport' content='width=device-width,initial-scale=1'><body style='margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:16px;background:#33204f;color:#fff;font:600 18px sans-serif;text-align:center;padding:24px;box-sizing:border-box'><b style='font-size:28px'>Sin conexión</b><span>Nubalia necesita internet para abrir. Revisa tu Wi-Fi o tus datos.</span><a href='" + JUEGO + "' style='background:#ff6b57;color:#fff;padding:16px 28px;border-radius:16px;text-decoration:none'>Reintentar</a></body></html>";
}
