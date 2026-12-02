package cl.marafletes.pendientes;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Insets;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import cl.marafletes.pendientes.MainActivity;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String INICIO = "file:///android_asset/index.html";
    private static final int RC_ARCHIVO = 12;
    private static final int RC_CONTACTO = 17;
    private static final int RC_EXPORTAR = 14;
    private static final int RC_FONDO = 15;
    private static final int RC_MIC = 16;
    private static final int RC_PERMISOS = 13;
    private static final int RC_VOZ = 11;
    private String accionPendiente;
    private ValueCallback<Uri[]> archivoCb;
    private LocationListener escuchaGps;
    private String escuchaPendiente;
    private String exportPendiente;
    private Uri fotoUri;
    private LocationManager lm;
    private SpeechRecognizer reconocedor;
    private TextToSpeech tts;
    private WebView web;
    private Actualizador actualizador;
    static volatile boolean enPrimerPlano = false;
    private static WeakReference<MainActivity> actual = new WeakReference<>(null);
    private boolean escuchando = false;
    private boolean entregado = true;
    private boolean silenciado = false;
    private final StringBuilder textoSesion = new StringBuilder();
    private String parcial = "";
    private String destinoEscucha = "voz";
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<String> jsPendiente = new ArrayList();
    private boolean ttsListo = false;
    private boolean gpsPedido = false;
    private boolean paginaLista = false;
    private String dictadoDestino = "voz";
    private final RecognitionListener oyente = new AnonymousClass3();

    static void avisarPagina() {
        MainActivity a = actual.get();
        if (a == null || !a.paginaLista) {
            return;
        }
        a.js("window.mfSync&&mfSync()");
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        actual = new WeakReference<>(this);
        Notifs.crearCanal(this);
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(-16053492);
        this.web = new WebView(this);
        this.web.setBackgroundColor(-16053492);
        raiz.addView(this.web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(raiz);
        if (Build.VERSION.SDK_INT >= 35) {
            raiz.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { // from class: cl.marafletes.pendientes.MainActivity$$ExternalSyntheticLambda2
                @Override // android.view.View.OnApplyWindowInsetsListener
                public final WindowInsets onApplyWindowInsets(View view, WindowInsets windowInsets) {
                    return MainActivity.lambda$onCreate$0(view, windowInsets);
                }
            });
        }
        WebSettings s = this.web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        s.setCacheMode(2);
        int verGuardada = getSharedPreferences("mf", 0).getInt("versionCode", 0);
        if (verGuardada != codigoVersion()) {
            this.web.clearCache(true);
            getSharedPreferences("mf", 0).edit().putInt("versionCode", codigoVersion()).apply();
        }
        this.web.addJavascriptInterface(new Puente(), "MFNative");
        this.web.setWebViewClient(new WebViewClient() { // from class: cl.marafletes.pendientes.MainActivity.1
            @Override // android.webkit.WebViewClient
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith("file:///android_asset/")) {
                    return false;
                }
                MainActivity.this.abrirExterno(u);
                return true;
            }

            @Override // android.webkit.WebViewClient
            public void onPageFinished(WebView v, String url) {
                MainActivity.this.paginaLista = true;
                for (String c : MainActivity.this.jsPendiente) {
                    MainActivity.this.js(c);
                }
                MainActivity.this.jsPendiente.clear();
            }
        });
        this.web.setWebChromeClient(new WebChromeClient() { // from class: cl.marafletes.pendientes.MainActivity.2
            @Override // android.webkit.WebChromeClient
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams p) {
                if (MainActivity.this.archivoCb != null) {
                    MainActivity.this.archivoCb.onReceiveValue(null);
                }
                MainActivity.this.archivoCb = cb;
                MainActivity.this.fotoUri = null;
                boolean fotos = String.join(",", p.getAcceptTypes()).contains("image");
                Intent i = new Intent("android.intent.action.GET_CONTENT");
                i.addCategory("android.intent.category.OPENABLE");
                i.setType(fotos ? "image/*" : "*/*");
                Intent ch = Intent.createChooser(i, fotos ? "Foto del servicio" : "Elegir respaldo");
                if (fotos) {
                    i.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
                    try {
                        ContentValues cv = new ContentValues();
                        cv.put("_display_name", "MF_" + System.currentTimeMillis() + ".jpg");
                        cv.put("mime_type", "image/jpeg");
                        MainActivity.this.fotoUri = MainActivity.this.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                        Intent cam = new Intent("android.media.action.IMAGE_CAPTURE");
                        cam.putExtra("output", MainActivity.this.fotoUri);
                        ch.putExtra("android.intent.extra.INITIAL_INTENTS", new Intent[]{cam});
                    } catch (Exception e) {
                        MainActivity.this.fotoUri = null;
                    }
                }
                try {
                    MainActivity.this.startActivityForResult(ch, MainActivity.RC_ARCHIVO);
                    return true;
                } catch (ActivityNotFoundException e2) {
                    MainActivity.this.archivoCb = null;
                    return false;
                }
            }
        });
        this.tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { // from class: cl.marafletes.pendientes.MainActivity$$ExternalSyntheticLambda3
            @Override // android.speech.tts.TextToSpeech.OnInitListener
            public final void onInit(int i) {
                MainActivity.this.lambda$onCreate$1(i);
            }
        });
        this.lm = (LocationManager) getSystemService("location");
        leerAccion(getIntent());
        this.web.loadUrl(INICIO);
        this.actualizador = new Actualizador(this);
        this.h.postDelayed(() -> this.actualizador.revisarAlAbrir(), 2500L);
    }

    static /* synthetic */ WindowInsets lambda$onCreate$0(View v, WindowInsets insets) {
        Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
        v.setPadding(i.left, i.top, i.right, i.bottom);
        return WindowInsets.CONSUMED;
    }

    public /* synthetic */ void lambda$onCreate$1(int st) {
        if (st == 0) {
            int r = this.tts.setLanguage(new Locale("es", "CL"));
            if (r < 0) {
                this.tts.setLanguage(new Locale("es"));
            }
            this.ttsListo = true;
        }
    }

    private int codigoVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    public String nombreVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private void ejecutar(String codigo) {
        if (!this.paginaLista) {
            this.jsPendiente.add(codigo);
        } else {
            js(codigo);
        }
    }

    private void leerAccion(Intent i) {
        if (i == null) {
            return;
        }
        String recibido = null;
        if ("android.intent.action.VIEW".equals(i.getAction()) && i.getData() != null && "https".equals(i.getData().getScheme())) {
            recibido = i.getDataString();
        } else if ("android.intent.action.SEND".equals(i.getAction())) {
            recibido = i.getStringExtra("android.intent.extra.TEXT");
        }
        if (recibido != null) {
            i.setAction("android.intent.action.MAIN");
            i.setData(null);
            marcarClipVisto(recibido);
            ejecutar("window.mfRecibir&&mfRecibir(" + JSONObject.quote(recibido) + ")");
            return;
        }
        String a = i.getStringExtra("accion");
        if (a == null) {
            return;
        }
        i.removeExtra("accion");
        ejecutar("window.mfAccion&&mfAccion(" + JSONObject.quote(a) + ")");
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public void onWindowFocusChanged(boolean foco) {
        super.onWindowFocusChanged(foco);
        if (foco) {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService("clipboard");
                ClipData c = cm.getPrimaryClip();
                if (c != null && c.getItemCount() != 0 && c.getItemAt(0).getText() != null) {
                    String t = c.getItemAt(0).getText().toString();
                    if (t.contains("marafletes.cl/mf#") && !t.equals(getSharedPreferences("mf", 0).getString("ultimoClip", ""))) {
                        marcarClipVisto(t);
                        ejecutar("window.mfRecibir&&mfRecibir(" + JSONObject.quote(t) + ")");
                    }
                }
            } catch (Exception e) {
            }
        }
    }

    private void marcarClipVisto(String t) {
        getSharedPreferences("mf", 0).edit().putString("ultimoClip", t).apply();
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        leerAccion(i);
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        enPrimerPlano = true;
        if (this.gpsPedido) {
            iniciarGps();
        }
        if (this.paginaLista) {
            js("window.mfResume&&mfResume()");
        }
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        enPrimerPlano = false;
        detenerGps();
        if (this.escuchando) {
            detenerEscucha();
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        if (this.tts != null) {
            this.tts.shutdown();
        }
        cancelarEscucha();
        if (this.reconocedor != null) {
            this.reconocedor.destroy();
        }
        super.onDestroy();
    }

    public void escuchar(String destino) {
        if (!tiene("android.permission.RECORD_AUDIO")) {
            this.escuchaPendiente = destino;
            requestPermissions(new String[]{"android.permission.RECORD_AUDIO"}, 16);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            dictarConDialogo(destino);
            return;
        }
        cancelarEscucha();
        this.destinoEscucha = destino == null ? "voz" : destino;
        this.textoSesion.setLength(0);
        this.parcial = "";
        this.entregado = false;
        this.escuchando = true;
        if (this.reconocedor == null) {
            this.reconocedor = SpeechRecognizer.createSpeechRecognizer(this);
            this.reconocedor.setRecognitionListener(this.oyente);
        }
        silenciar(true);
        arrancar();
    }

    public void arrancar() {
        if (!this.escuchando || this.reconocedor == null) {
            return;
        }
        Intent i = new Intent("android.speech.action.RECOGNIZE_SPEECH");
        i.putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form");
        i.putExtra("android.speech.extra.LANGUAGE", "es-CL");
        i.putExtra("android.speech.extra.PARTIAL_RESULTS", true);
        i.putExtra("android.speech.extra.MAX_RESULTS", 1);
        i.putExtra("calling_package", getPackageName());
        i.putExtra("android.speech.extras.SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS", 5000L);
        i.putExtra("android.speech.extras.SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS", 5000L);
        i.putExtra("android.speech.extras.SPEECH_INPUT_MINIMUM_LENGTH_MILLIS", 15000L);
        try {
            this.reconocedor.startListening(i);
        } catch (Exception e) {
            this.h.postDelayed(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$$ExternalSyntheticLambda5
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.arrancar();
                }
            }, 400L);
        }
    }

    public String textoTotal() {
        return (((Object) this.textoSesion) + " " + this.parcial).trim().replaceAll("\\s+", " ");
    }

    public void consolidarParcial() {
        if (this.parcial.trim().isEmpty()) {
            return;
        }
        if (this.textoSesion.length() > 0) {
            this.textoSesion.append(' ');
        }
        this.textoSesion.append(this.parcial.trim());
        this.parcial = "";
    }

    /* renamed from: cl.marafletes.pendientes.MainActivity$3, reason: invalid class name */
    class AnonymousClass3 implements RecognitionListener {
        AnonymousClass3() {
        }

        @Override // android.speech.RecognitionListener
        public void onPartialResults(Bundle b) {
            ArrayList<String> r = b.getStringArrayList("results_recognition");
            if (r != null && !r.isEmpty() && !r.get(0).trim().isEmpty()) {
                MainActivity.this.parcial = r.get(0);
                MainActivity.this.js("window.mfVozParcial&&mfVozParcial(" + JSONObject.quote(MainActivity.this.destinoEscucha) + "," + JSONObject.quote(MainActivity.this.textoTotal()) + ")");
            }
        }

        @Override // android.speech.RecognitionListener
        public void onResults(Bundle b) {
            ArrayList<String> r = b.getStringArrayList("results_recognition");
            if (r != null && !r.isEmpty() && !r.get(0).trim().isEmpty()) {
                MainActivity.this.parcial = r.get(0);
            }
            MainActivity.this.consolidarParcial();
            MainActivity.this.js("window.mfVozParcial&&mfVozParcial(" + JSONObject.quote(MainActivity.this.destinoEscucha) + "," + JSONObject.quote(MainActivity.this.textoTotal()) + ")");
            boolean z = MainActivity.this.escuchando;
            MainActivity mainActivity = MainActivity.this;
            if (!z) {
                mainActivity.entregar();
            } else {
                mainActivity.h.postDelayed(MainActivity.this::arrancar, 80L);
            }
        }

        @Override // android.speech.RecognitionListener
        public void onError(int error) {
            MainActivity.this.consolidarParcial();
            MainActivity mainActivity = MainActivity.this;
            if (error == 9) {
                mainActivity.escuchando = false;
                MainActivity.this.entregar();
            } else {
                if (mainActivity.escuchando) {
                    if (error == 8) {
                        try {
                            MainActivity.this.reconocedor.cancel();
                        } catch (Exception e) {
                        }
                    }
                    MainActivity.this.h.postDelayed(MainActivity.this::arrancar, error == 8 ? 400L : 120L);
                    return;
                }
                MainActivity.this.entregar();
            }
        }

        @Override // android.speech.RecognitionListener
        public void onReadyForSpeech(Bundle b) {
        }

        @Override // android.speech.RecognitionListener
        public void onBeginningOfSpeech() {
        }

        @Override // android.speech.RecognitionListener
        public void onRmsChanged(float v) {
        }

        @Override // android.speech.RecognitionListener
        public void onBufferReceived(byte[] b) {
        }

        @Override // android.speech.RecognitionListener
        public void onEndOfSpeech() {
        }

        @Override // android.speech.RecognitionListener
        public void onEvent(int t, Bundle b) {
        }
    }

    public void detenerEscucha() {
        if (!this.escuchando) {
            entregar();
            return;
        }
        this.escuchando = false;
        try {
            this.reconocedor.stopListening();
        } catch (Exception e) {
        }
        this.h.postDelayed(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.entregar();
            }
        }, 2000L);
    }

    public void entregar() {
        if (this.entregado) {
            return;
        }
        this.entregado = true;
        this.h.removeCallbacksAndMessages(null);
        silenciar(false);
        String t = textoTotal();
        js("window.mfDictado&&mfDictado(" + JSONObject.quote(this.destinoEscucha) + "," + (t.isEmpty() ? "null" : JSONObject.quote(t)) + ")");
    }

    public void cancelarEscucha() {
        this.escuchando = false;
        this.entregado = true;
        this.h.removeCallbacksAndMessages(null);
        try {
            if (this.reconocedor != null) {
                this.reconocedor.cancel();
            }
        } catch (Exception e) {
        }
        silenciar(false);
    }

    private void silenciar(boolean si) {
        if (si == this.silenciado) {
            return;
        }
        AudioManager am = (AudioManager) getSystemService("audio");
        int[] iArr = {3, 5, 1};
        for (int i = 0; i < 3; i++) {
            int s = iArr[i];
            try {
                am.adjustStreamVolume(s, si ? -100 : 100, 0);
            } catch (Exception e) {
            }
        }
        this.silenciado = si;
    }

    public void dictarConDialogo(String destino) {
        this.dictadoDestino = destino == null ? "voz" : destino;
        Intent i = new Intent("android.speech.action.RECOGNIZE_SPEECH");
        i.putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form");
        i.putExtra("android.speech.extra.LANGUAGE", "es-CL");
        i.putExtra("android.speech.extra.PROMPT", "nota".equals(destino) ? "¿Cómo terminó el servicio?" : "Dicta el servicio…");
        try {
            startActivityForResult(i, RC_VOZ);
        } catch (ActivityNotFoundException e) {
            toastJs("Instala o activa la app de Google para dictar por voz");
            js("window.mfDictado&&mfDictado(" + JSONObject.quote(this.dictadoDestino) + ",null)");
        }
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        this.web.evaluateJavascript("window.mfAtras?mfAtras():false", new ValueCallback() { // from class: cl.marafletes.pendientes.MainActivity$$ExternalSyntheticLambda0
            @Override // android.webkit.ValueCallback
            public final void onReceiveValue(Object obj) {
                MainActivity.this.lambda$onBackPressed$2((String) obj);
            }
        });
    }

    public /* synthetic */ void lambda$onBackPressed$2(String v) {
        if (!"true".equals(v)) {
            moveTaskToBack(true);
        }
    }

    public void js(final String codigo) {
        runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$$ExternalSyntheticLambda4
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$js$3(codigo);
            }
        });
    }

    public /* synthetic */ void lambda$js$3(String codigo) {
        this.web.evaluateJavascript(codigo, null);
    }

    private void toastJs(String msg) {
        js("window.toast&&toast(" + JSONObject.quote(msg) + ")");
    }

    public void abrirExterno(String url) {
        try {
            Intent i = url.startsWith("intent:") ? Intent.parseUri(url, 1) : new Intent("android.intent.action.VIEW", Uri.parse(url));
            i.addFlags(268435456);
            startActivity(i);
        } catch (Exception e) {
            toastJs("No hay una app para abrir esto");
        }
    }

    public boolean tiene(String permiso) {
        return checkSelfPermission(permiso) == 0;
    }

    public void pedirPermisosBasicos() {
        List<String> faltan = new ArrayList<>();
        if (!tiene("android.permission.ACCESS_FINE_LOCATION")) {
            faltan.add("android.permission.ACCESS_FINE_LOCATION");
            faltan.add("android.permission.ACCESS_COARSE_LOCATION");
        }
        if (Build.VERSION.SDK_INT >= 33 && !tiene("android.permission.POST_NOTIFICATIONS")) {
            faltan.add("android.permission.POST_NOTIFICATIONS");
        }
        if (faltan.isEmpty()) {
            js("window.mfPermisos&&mfPermisos()");
        } else {
            requestPermissions((String[]) faltan.toArray(new String[0]), RC_PERMISOS);
        }
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int rc, String[] p, int[] r) {
        super.onRequestPermissionsResult(rc, p, r);
        if (rc == 16) {
            String d = this.escuchaPendiente;
            this.escuchaPendiente = null;
            if (!tiene("android.permission.RECORD_AUDIO") || d == null) {
                toastJs("Permite el micrófono para dictar");
                js("window.mfDictado&&mfDictado(" + JSONObject.quote(d == null ? "voz" : d) + ",null)");
                return;
            } else {
                escuchar(d);
                return;
            }
        }
        if (this.gpsPedido) {
            iniciarGps();
        }
        js("window.mfPermisos&&mfPermisos()");
    }

    public void iniciarGps() {
        if (this.escuchaGps != null || !tiene("android.permission.ACCESS_FINE_LOCATION")) {
            return;
        }
        this.escuchaGps = new LocationListener() { // from class: cl.marafletes.pendientes.MainActivity.4
            @Override // android.location.LocationListener
            public void onLocationChanged(Location l) {
                MainActivity.this.enviarPos(l);
            }

            @Override // android.location.LocationListener
            public void onProviderEnabled(String p) {
            }

            @Override // android.location.LocationListener
            public void onProviderDisabled(String p) {
            }

            @Override // android.location.LocationListener
            public void onStatusChanged(String p, int s, Bundle b) {
            }
        };
        Location ult = null;
        try {
            String[] strArr = {"gps", "network"};
            for (int i = 0; i < 2; i++) {
                String prov = strArr[i];
                if (this.lm.getAllProviders().contains(prov)) {
                    this.lm.requestLocationUpdates(prov, 10000L, 10.0f, this.escuchaGps);
                    Location l = this.lm.getLastKnownLocation(prov);
                    if (l != null && (ult == null || l.getTime() > ult.getTime())) {
                        ult = l;
                    }
                }
            }
            if (ult == null || System.currentTimeMillis() - ult.getTime() >= 300000) {
                return;
            }
            enviarPos(ult);
        } catch (SecurityException e) {
            this.escuchaGps = null;
        }
    }

    public void detenerGps() {
        if (this.escuchaGps != null) {
            try {
                this.lm.removeUpdates(this.escuchaGps);
            } catch (Exception e) {
            }
            this.escuchaGps = null;
        }
    }

    public void enviarPos(Location l) {
        js("window.mfPos&&mfPos(" + l.getLatitude() + "," + l.getLongitude() + "," + (l.hasAccuracy() ? l.getAccuracy() : 50.0f) + ")");
    }

    @Override // android.app.Activity
    protected void onActivityResult(int rc, int res, Intent data) {
        ArrayList<String> r;
        super.onActivityResult(rc, res, data);
        if (rc == RC_VOZ) {
            String texto = null;
            if (res == -1 && data != null && (r = data.getStringArrayListExtra("android.speech.extra.RESULTS")) != null && !r.isEmpty()) {
                texto = r.get(0);
            }
            js("window.mfDictado&&mfDictado(" + JSONObject.quote(this.dictadoDestino) + "," + (texto == null ? "null" : JSONObject.quote(texto)) + ")");
            return;
        }
        if (rc == RC_CONTACTO) {
            if (res == -1 && data != null && data.getData() != null) {
                try {
                    Cursor c = getContentResolver().query(data.getData(), new String[]{"display_name", "data1"}, null, null, null);
                    if (c != null) {
                        try {
                            if (c.moveToFirst()) {
                                js("window.mfContacto&&mfContacto(" + JSONObject.quote(c.getString(0)) + "," + JSONObject.quote(c.getString(1)) + ")");
                            }
                        } finally {
                        }
                    }
                    if (c != null) {
                        c.close();
                        return;
                    }
                    return;
                } catch (Exception e) {
                    return;
                }
            }
            return;
        }
        if (rc != RC_ARCHIVO) {
            if (rc == RC_EXPORTAR) {
                if (res == -1 && data != null && data.getData() != null && this.exportPendiente != null) {
                    try {
                        OutputStream os = getContentResolver().openOutputStream(data.getData());
                        try {
                            os.write(this.exportPendiente.getBytes(StandardCharsets.UTF_8));
                            toastJs("Respaldo guardado");
                            if (os != null) {
                                os.close();
                            }
                        } finally {
                        }
                    } catch (Exception e2) {
                        toastJs("No se pudo guardar el respaldo");
                    }
                }
                this.exportPendiente = null;
                return;
            }
            if (rc == RC_FONDO) {
                js("window.mfPermisos&&mfPermisos()");
                return;
            }
            return;
        }
        Uri[] r2 = null;
        if (res == -1) {
            if (data != null && data.getClipData() != null) {
                r2 = new Uri[data.getClipData().getItemCount()];
                for (int k = 0; k < r2.length; k++) {
                    r2[k] = data.getClipData().getItemAt(k).getUri();
                }
            } else if (data != null && data.getData() != null) {
                r2 = new Uri[]{data.getData()};
            } else if (this.fotoUri != null) {
                r2 = new Uri[]{this.fotoUri};
            }
        } else if (this.fotoUri != null) {
            try {
                getContentResolver().delete(this.fotoUri, null, null);
            } catch (Exception e3) {
            }
        }
        if (this.archivoCb != null) {
            this.archivoCb.onReceiveValue(r2);
        }
        this.archivoCb = null;
        this.fotoUri = null;
    }

    class Puente {
        private Puente() {
        }

        @JavascriptInterface
        public boolean esNativo() {
            return true;
        }

        @JavascriptInterface
        public String version() {
            return MainActivity.this.nombreVersion();
        }

        @JavascriptInterface
        public void buscarActualizacion() {
            MainActivity.this.runOnUiThread(() -> MainActivity.this.actualizador.revisar(true));
        }

        @JavascriptInterface
        public void hablar(String t) {
            if (MainActivity.this.ttsListo) {
                MainActivity.this.tts.speak(t, 0, null, "mf");
            }
        }

        public /* synthetic */ void lambda$dictar$0(String destino) {
            MainActivity.this.dictarConDialogo(destino);
        }

        @JavascriptInterface
        public void dictar(final String destino) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$dictar$0(destino);
                }
            });
        }

        public /* synthetic */ void lambda$escuchar$1(String destino) {
            MainActivity.this.escuchar(destino);
        }

        @JavascriptInterface
        public void escuchar(final String destino) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda12
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$escuchar$1(destino);
                }
            });
        }

        @JavascriptInterface
        public void detener() {
            MainActivity mainActivity = MainActivity.this;
            final MainActivity mainActivity2 = MainActivity.this;
            mainActivity.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda4
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.detenerEscucha();
                }
            });
        }

        @JavascriptInterface
        public void cancelarEscucha() {
            MainActivity mainActivity = MainActivity.this;
            final MainActivity mainActivity2 = MainActivity.this;
            mainActivity.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda9
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.cancelarEscucha();
                }
            });
        }

        @JavascriptInterface
        public void compartirWhatsApp(final String texto, final String numero) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$compartirWhatsApp$2(numero, texto);
                }
            });
        }

        public /* synthetic */ void lambda$compartirWhatsApp$2(String numero, String texto) {
            if (numero != null && !numero.isEmpty()) {
                MainActivity.this.abrirExterno("https://wa.me/" + numero + "?text=" + Uri.encode(texto));
                return;
            }
            String[] strArr = {"com.whatsapp", "com.whatsapp.w4b"};
            for (int i = 0; i < 2; i++) {
                String pkg = strArr[i];
                try {
                    Intent i2 = new Intent("android.intent.action.SEND").setType("text/plain").setPackage(pkg).putExtra("android.intent.extra.TEXT", texto);
                    MainActivity.this.startActivity(i2);
                    return;
                } catch (ActivityNotFoundException e) {
                }
            }
            Intent i3 = new Intent("android.intent.action.SEND").setType("text/plain").putExtra("android.intent.extra.TEXT", texto);
            MainActivity.this.startActivity(Intent.createChooser(i3, "Enviar servicio"));
        }

        @JavascriptInterface
        public void elegirContacto() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda8
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$elegirContacto$3();
                }
            });
        }

        public /* synthetic */ void lambda$elegirContacto$3() {
            try {
                MainActivity.this.startActivityForResult(new Intent("android.intent.action.PICK", ContactsContract.CommonDataKinds.Phone.CONTENT_URI), MainActivity.RC_CONTACTO);
            } catch (ActivityNotFoundException e) {
            }
        }

        @JavascriptInterface
        public void compartirFotos(final String texto, String fotosJson) {
            final ArrayList<Uri> uris = new ArrayList<>();
            try {
                JSONArray a = new JSONArray(fotosJson);
                for (int k = 0; k < a.length(); k++) {
                    ContentValues cv = new ContentValues();
                    cv.put("_display_name", "MF_" + System.currentTimeMillis() + "_" + k + ".jpg");
                    cv.put("mime_type", "image/jpeg");
                    Uri u = MainActivity.this.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                    OutputStream o = MainActivity.this.getContentResolver().openOutputStream(u);
                    try {
                        o.write(Base64.decode(a.getString(k), 0));
                        if (o != null) {
                            o.close();
                        }
                        uris.add(u);
                    } finally {
                    }
                }
            } catch (Exception e) {
                uris.clear();
            }
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda6
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$compartirFotos$4(uris, texto);
                }
            });
        }

        public /* synthetic */ void lambda$compartirFotos$4(ArrayList uris, String texto) {
            Intent i = new Intent(uris.isEmpty() ? "android.intent.action.SEND" : "android.intent.action.SEND_MULTIPLE").putExtra("android.intent.extra.TEXT", texto);
            if (uris.isEmpty()) {
                i.setType("text/plain");
            } else {
                i.setType("image/jpeg").putParcelableArrayListExtra("android.intent.extra.STREAM", uris).addFlags(1);
            }
            String[] strArr = {"com.whatsapp", "com.whatsapp.w4b"};
            for (int i2 = 0; i2 < 2; i2++) {
                String pkg = strArr[i2];
                try {
                    MainActivity.this.startActivity(new Intent(i).setPackage(pkg));
                    return;
                } catch (ActivityNotFoundException e) {
                }
            }
            MainActivity.this.startActivity(Intent.createChooser(i, "Enviar reporte"));
        }

        @JavascriptInterface
        public void configSync(String canal, String dispositivo, boolean instantaneo, String nombre, String rol) {
            SyncReceiver.configurar(MainActivity.this.getApplicationContext(), canal == null ? "" : canal.replace("marafletes-", ""), dispositivo == null ? "" : dispositivo, instantaneo, nombre == null ? "" : nombre, rol == null ? "chofer" : rol);
        }

        @JavascriptInterface
        public void bateria() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda5
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$bateria$5();
                }
            });
        }

        public /* synthetic */ void lambda$bateria$5() {
            try {
                MainActivity.this.startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + MainActivity.this.getPackageName())));
            } catch (Exception e) {
                try {
                    MainActivity.this.startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"));
                } catch (Exception e2) {
                    MainActivity.this.abrirAjustesApp();
                }
            }
        }

        @JavascriptInterface
        public String bandejaSync() {
            return SyncReceiver.tomarBandeja(MainActivity.this.getApplicationContext());
        }

        @JavascriptInterface
        public void ajustesEnlaces() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda7
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$ajustesEnlaces$6();
                }
            });
        }

        public /* synthetic */ void lambda$ajustesEnlaces$6() {
            try {
                if (Build.VERSION.SDK_INT >= 31) {
                    MainActivity.this.startActivity(new Intent("android.settings.APP_OPEN_BY_DEFAULT_SETTINGS", Uri.parse("package:" + MainActivity.this.getPackageName())));
                    return;
                }
            } catch (Exception e) {
            }
            MainActivity.this.abrirAjustesApp();
        }

        @JavascriptInterface
        public void notificar(String titulo, String cuerpo, String tag) {
            Notifs.mostrar(MainActivity.this, tag == null ? "mf" : tag, titulo, cuerpo);
        }

        @JavascriptInterface
        public void sincronizar(String json) {
            Alarmas.sincronizar(MainActivity.this.getApplicationContext(), json);
        }

        @JavascriptInterface
        public void widget(String titulo, String linea, String extra) {
            WidgetMF.guardar(MainActivity.this.getApplicationContext(), titulo, linea, extra);
        }

        @JavascriptInterface
        public void compartir(final String texto) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda13
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$compartir$7(texto);
                }
            });
        }

        public /* synthetic */ void lambda$compartir$7(String texto) {
            Intent i = new Intent("android.intent.action.SEND");
            i.setType("text/plain");
            i.putExtra("android.intent.extra.TEXT", texto);
            MainActivity.this.startActivity(Intent.createChooser(i, "Compartir"));
        }

        public /* synthetic */ void lambda$abrir$8(String url) {
            MainActivity.this.abrirExterno(url);
        }

        @JavascriptInterface
        public void abrir(final String url) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda10
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$abrir$8(url);
                }
            });
        }

        @JavascriptInterface
        public void guardarArchivo(final String nombre, final String contenido) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$guardarArchivo$9(contenido, nombre);
                }
            });
        }

        public /* synthetic */ void lambda$guardarArchivo$9(String contenido, String nombre) {
            MainActivity.this.exportPendiente = contenido;
            Intent i = new Intent("android.intent.action.CREATE_DOCUMENT");
            i.addCategory("android.intent.category.OPENABLE");
            i.setType("application/json");
            i.putExtra("android.intent.extra.TITLE", nombre);
            MainActivity.this.startActivityForResult(i, MainActivity.RC_EXPORTAR);
        }

        @JavascriptInterface
        public void pedirPermisos() {
            MainActivity mainActivity = MainActivity.this;
            final MainActivity mainActivity2 = MainActivity.this;
            mainActivity.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda14
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.pedirPermisosBasicos();
                }
            });
        }

        @JavascriptInterface
        public void permisoFondo() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda11
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$permisoFondo$10();
                }
            });
        }

        public /* synthetic */ void lambda$permisoFondo$10() {
            if (!MainActivity.this.tiene("android.permission.ACCESS_FINE_LOCATION")) {
                MainActivity.this.pedirPermisosBasicos();
            } else if (Build.VERSION.SDK_INT >= 29 && !MainActivity.this.tiene("android.permission.ACCESS_BACKGROUND_LOCATION")) {
                MainActivity.this.requestPermissions(new String[]{"android.permission.ACCESS_BACKGROUND_LOCATION"}, MainActivity.RC_FONDO);
            } else {
                MainActivity.this.abrirAjustesApp();
            }
        }

        @JavascriptInterface
        public void ajustesApp() {
            MainActivity mainActivity = MainActivity.this;
            final MainActivity mainActivity2 = MainActivity.this;
            mainActivity.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda3
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.abrirAjustesApp();
                }
            });
        }

        /* JADX WARN: Removed duplicated region for block: B:17:0x0058 A[Catch: Exception -> 0x007d, TryCatch #0 {Exception -> 0x007d, blocks: (B:3:0x0005, B:5:0x001c, B:9:0x002a, B:11:0x0035, B:15:0x0043, B:17:0x0058, B:19:0x005f), top: B:2:0x0005 }] */
        @android.webkit.JavascriptInterface
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        public java.lang.String permisos() {
            /*
                r7 = this;
                org.json.JSONObject r0 = new org.json.JSONObject
                r0.<init>()
                java.lang.String r1 = "gps"
                cl.marafletes.pendientes.MainActivity r2 = cl.marafletes.pendientes.MainActivity.this     // Catch: java.lang.Exception -> L7d
                java.lang.String r3 = "android.permission.ACCESS_FINE_LOCATION"
                boolean r2 = cl.marafletes.pendientes.MainActivity.m33$$Nest$mtiene(r2, r3)     // Catch: java.lang.Exception -> L7d
                r0.put(r1, r2)     // Catch: java.lang.Exception -> L7d
                java.lang.String r1 = "fondo"
                int r2 = android.os.Build.VERSION.SDK_INT     // Catch: java.lang.Exception -> L7d
                r3 = 29
                r4 = 0
                r5 = 1
                if (r2 < r3) goto L29
                cl.marafletes.pendientes.MainActivity r2 = cl.marafletes.pendientes.MainActivity.this     // Catch: java.lang.Exception -> L7d
                java.lang.String r3 = "android.permission.ACCESS_BACKGROUND_LOCATION"
                boolean r2 = cl.marafletes.pendientes.MainActivity.m33$$Nest$mtiene(r2, r3)     // Catch: java.lang.Exception -> L7d
                if (r2 == 0) goto L27
                goto L29
            L27:
                r2 = r4
                goto L2a
            L29:
                r2 = r5
            L2a:
                r0.put(r1, r2)     // Catch: java.lang.Exception -> L7d
                java.lang.String r1 = "notif"
                int r2 = android.os.Build.VERSION.SDK_INT     // Catch: java.lang.Exception -> L7d
                r3 = 33
                if (r2 < r3) goto L42
                cl.marafletes.pendientes.MainActivity r2 = cl.marafletes.pendientes.MainActivity.this     // Catch: java.lang.Exception -> L7d
                java.lang.String r3 = "android.permission.POST_NOTIFICATIONS"
                boolean r2 = cl.marafletes.pendientes.MainActivity.m33$$Nest$mtiene(r2, r3)     // Catch: java.lang.Exception -> L7d
                if (r2 == 0) goto L40
                goto L42
            L40:
                r2 = r4
                goto L43
            L42:
                r2 = r5
            L43:
                r0.put(r1, r2)     // Catch: java.lang.Exception -> L7d
                cl.marafletes.pendientes.MainActivity r1 = cl.marafletes.pendientes.MainActivity.this     // Catch: java.lang.Exception -> L7d
                java.lang.String r2 = "alarm"
                java.lang.Object r1 = r1.getSystemService(r2)     // Catch: java.lang.Exception -> L7d
                android.app.AlarmManager r1 = (android.app.AlarmManager) r1     // Catch: java.lang.Exception -> L7d
                java.lang.String r2 = "exactas"
                int r3 = android.os.Build.VERSION.SDK_INT     // Catch: java.lang.Exception -> L7d
                r6 = 31
                if (r3 < r6) goto L5e
                boolean r3 = r1.canScheduleExactAlarms()     // Catch: java.lang.Exception -> L7d
                if (r3 == 0) goto L5f
            L5e:
                r4 = r5
            L5f:
                r0.put(r2, r4)     // Catch: java.lang.Exception -> L7d
                cl.marafletes.pendientes.MainActivity r2 = cl.marafletes.pendientes.MainActivity.this     // Catch: java.lang.Exception -> L7d
                java.lang.String r3 = "power"
                java.lang.Object r2 = r2.getSystemService(r3)     // Catch: java.lang.Exception -> L7d
                android.os.PowerManager r2 = (android.os.PowerManager) r2     // Catch: java.lang.Exception -> L7d
                java.lang.String r3 = "bateria"
                cl.marafletes.pendientes.MainActivity r4 = cl.marafletes.pendientes.MainActivity.this     // Catch: java.lang.Exception -> L7d
                java.lang.String r4 = r4.getPackageName()     // Catch: java.lang.Exception -> L7d
                boolean r4 = r2.isIgnoringBatteryOptimizations(r4)     // Catch: java.lang.Exception -> L7d
                r0.put(r3, r4)     // Catch: java.lang.Exception -> L7d
                goto L7e
            L7d:
                r1 = move-exception
            L7e:
                java.lang.String r1 = r0.toString()
                return r1
            */
            throw new UnsupportedOperationException("Method not decompiled: cl.marafletes.pendientes.MainActivity.Puente.permisos():java.lang.String");
        }

        @JavascriptInterface
        public void gps(final boolean activar) {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: cl.marafletes.pendientes.MainActivity$Puente$$ExternalSyntheticLambda15
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.Puente.this.lambda$gps$11(activar);
                }
            });
        }

        public /* synthetic */ void lambda$gps$11(boolean activar) {
            MainActivity.this.gpsPedido = activar;
            MainActivity mainActivity = MainActivity.this;
            if (activar) {
                boolean tiene = mainActivity.tiene("android.permission.ACCESS_FINE_LOCATION");
                MainActivity mainActivity2 = MainActivity.this;
                if (tiene) {
                    mainActivity2.iniciarGps();
                    return;
                } else {
                    mainActivity2.pedirPermisosBasicos();
                    return;
                }
            }
            mainActivity.detenerGps();
        }
    }

    public void abrirAjustesApp() {
        Intent i = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName()));
        startActivity(i);
    }
}
