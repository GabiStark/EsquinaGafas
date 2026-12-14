package com.gabi.esquinagafas;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {

    private static final String PKG_YOUTUBE = "com.google.android.youtube";
    private static final String PKG_PRIME = "com.amazon.avod.thirdpartyclient";
    private static final String PKG_MAPS = "com.google.android.apps.maps";

    private SharedPreferences prefs;
    private FrameLayout root;
    private View panel;
    private View marco;          // rectángulo que enseña dónde irá la ventana
    private TextView aviso;
    private Button btnEsquina;
    private TextView txtTamano;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("ajustes", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        construirPantalla();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pantallaCompleta();
        actualizarAviso();
        actualizarMarco();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) pantallaCompleta();
    }

    @Override
    public void onBackPressed() {
        // El botón Atrás solo muestra/oculta el menú, para no salir por error.
        panel.setVisibility(panel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
    }

    // ---------- Interfaz ----------

    private void construirPantalla() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setOnClickListener(v -> panel.setVisibility(
                panel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));

        marco = new View(this);
        GradientDrawable borde = new GradientDrawable();
        borde.setColor(Color.TRANSPARENT);
        borde.setStroke(3, Color.parseColor("#33FFFFFF"));
        marco.setBackground(borde);
        root.addView(marco, new FrameLayout.LayoutParams(10, 10));

        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(Color.parseColor("#E6202020"));
        fondo.setCornerRadius(dp(14));
        caja.setBackground(fondo);
        caja.setClickable(true); // que los toques en el menú no lo cierren

        TextView titulo = texto("Esquina Gafas", 20);
        caja.addView(titulo);

        aviso = texto("", 14);
        aviso.setTextColor(Color.parseColor("#FFB74D"));
        aviso.setPadding(0, dp(6), 0, dp(6));
        aviso.setOnClickListener(v -> abrirOpcionesDesarrollador());
        caja.addView(aviso);

        // Fila de ajustes: esquina y tamaño
        LinearLayout ajustes = fila();
        btnEsquina = boton("", v -> {
            prefs.edit().putBoolean("derecha", !esDerecha()).apply();
            refrescarAjustes();
        });
        ajustes.addView(btnEsquina);
        txtTamano = texto("", 15);
        txtTamano.setPadding(dp(16), 0, dp(8), 0);
        ajustes.addView(txtTamano);
        SeekBar barra = new SeekBar(this);
        barra.setMax(50);                       // 25 % .. 75 %
        barra.setProgress(tamano() - 25);
        barra.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                prefs.edit().putInt("tamano", p + 25).apply();
                refrescarAjustes();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        ajustes.addView(barra, new LinearLayout.LayoutParams(dp(220), ViewGroup.LayoutParams.WRAP_CONTENT));
        caja.addView(ajustes);

        // Accesos rápidos
        LinearLayout apps = fila();
        apps.addView(boton("YouTube", v -> abrirPaquete(PKG_YOUTUBE, "YouTube")));
        apps.addView(boton("Prime Video", v -> abrirPaquete(PKG_PRIME, "Prime Video")));
        apps.addView(boton("Maps", v -> abrirPaquete(PKG_MAPS, "Google Maps")));
        apps.addView(boton("Navegador", v -> abrirNavegador()));
        apps.addView(boton("Otras apps…", v -> elegirApp()));
        caja.addView(apps);

        LinearLayout extra = fila();
        extra.addView(boton("🔒 Bloquear pantalla", v -> bloquearPantalla()));
        extra.addView(boton("Recolocar última", v -> recolocarUltima()));
        extra.addView(boton("Ocultar menú", v -> panel.setVisibility(View.GONE)));
        caja.addView(extra);

        TextView ayuda = texto("Toca la zona negra para enseñar u ocultar este menú. "
                + "Bloquear: la pantalla deja de responder (para el bolsillo); para desbloquear toca las 4 esquinas "
                + "en orden: arriba-izq, arriba-der, abajo-der, abajo-izq. "
                + "Si una app se abre a pantalla completa, ciérrala desde Recientes y vuelve a abrirla desde aquí.", 12);
        ayuda.setTextColor(Color.GRAY);
        ayuda.setPadding(0, dp(8), 0, 0);
        caja.addView(ayuda);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(caja);
        panel = scroll;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.setMargins(dp(12), dp(12), dp(12), dp(12));
        root.addView(panel, lp);

        setContentView(root);
        refrescarAjustes();
    }

    private void refrescarAjustes() {
        btnEsquina.setText(esDerecha() ? "Esquina: DERECHA ▸" : "◂ Esquina: IZQUIERDA");
        txtTamano.setText("Tamaño: " + tamano() + " %");
        actualizarMarco();
    }

    private void actualizarMarco() {
        if (marco == null) return;
        Rect r = calcularVentana();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(r.width(), r.height());
        lp.leftMargin = r.left;
        lp.topMargin = r.top;
        marco.setLayoutParams(lp);
    }

    private void actualizarAviso() {
        if (freeformActivado()) {
            aviso.setVisibility(View.GONE);
        } else {
            aviso.setVisibility(View.VISIBLE);
            aviso.setText("⚠ Falta activar las ventanas de formato libre (toca aquí): en Opciones de desarrollador "
                    + "activa «Habilitar ventanas de formato libre» y «Forzar que las actividades se puedan redimensionar», "
                    + "y reinicia la Beam Pro.");
        }
    }

    // ---------- Lógica de ventanas ----------

    private boolean esDerecha() { return prefs.getBoolean("derecha", true); }
    private int tamano() { return prefs.getInt("tamano", 45); }

    /** Rectángulo 16:9 en la esquina superior elegida. */
    private Rect calcularVentana() {
        Rect pantalla = getWindowManager().getCurrentWindowMetrics().getBounds();
        int w = pantalla.width();
        int h = pantalla.height();
        int ancho = w * tamano() / 100;
        int alto = ancho * 9 / 16;
        if (alto > h) { alto = h; ancho = alto * 16 / 9; }
        int margen = dp(4);
        int izquierda = esDerecha() ? w - ancho - margen : margen;
        return new Rect(izquierda, margen, izquierda + ancho, margen + alto);
    }

    private boolean freeformActivado() {
        try {
            if (getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) return true;
            return Settings.Global.getInt(getContentResolver(), "enable_freeform_support", 0) != 0;
        } catch (Exception e) {
            return false;
        }
    }

    private void lanzarEnEsquina(Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ActivityOptions op = ActivityOptions.makeBasic();
        op.setLaunchBounds(calcularVentana());
        try {
            // Modo "freeform" (5). Método oculto: si el sistema no lo deja, basta con los límites.
            Method m = ActivityOptions.class.getMethod("setLaunchWindowingMode", int.class);
            m.invoke(op, 5);
        } catch (Throwable ignored) { }
        try {
            startActivity(intent, op.toBundle());
            if (intent.getComponent() != null) {
                prefs.edit().putString("ultima", intent.getComponent().flattenToString()).apply();
            } else if (intent.getPackage() != null) {
                prefs.edit().putString("ultimaPkg", intent.getPackage()).apply();
            }
            panel.setVisibility(View.GONE);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No se pudo abrir la app", Toast.LENGTH_LONG).show();
        }
    }

    private void abrirPaquete(String pkg, String nombre) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            Toast.makeText(this, nombre + " no está instalada", Toast.LENGTH_LONG).show();
            return;
        }
        lanzarEnEsquina(i);
    }

    private void abrirNavegador() {
        Intent ver = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"));
        ResolveInfo ri = getPackageManager().resolveActivity(ver, PackageManager.MATCH_DEFAULT_ONLY);
        String pkg = null;
        if (ri != null && ri.activityInfo != null && !"android".equals(ri.activityInfo.packageName)) {
            pkg = ri.activityInfo.packageName;
        }
        if (pkg != null) {
            Intent lanz = getPackageManager().getLaunchIntentForPackage(pkg);
            if (lanz != null) { lanzarEnEsquina(lanz); return; }
        }
        lanzarEnEsquina(ver);
    }

    private void recolocarUltima() {
        String c = prefs.getString("ultima", null);
        if (c == null) {
            Toast.makeText(this, "Todavía no has abierto ninguna app", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(ComponentName.unflattenFromString(c));
        lanzarEnEsquina(i);
    }

    private void elegirApp() {
        Intent q = new Intent(Intent.ACTION_MAIN);
        q.addCategory(Intent.CATEGORY_LAUNCHER);
        PackageManager pm = getPackageManager();
        List<ResolveInfo> lista = new ArrayList<>(pm.queryIntentActivities(q, 0));
        lista.removeIf(r -> r.activityInfo.packageName.equals(getPackageName()));
        Collections.sort(lista, (a, b) -> a.loadLabel(pm).toString()
                .compareToIgnoreCase(b.loadLabel(pm).toString()));
        String[] nombres = new String[lista.size()];
        for (int k = 0; k < lista.size(); k++) nombres[k] = lista.get(k).loadLabel(pm).toString();
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog)
                .setTitle("Elige una app")
                .setItems(nombres, (d, k) -> {
                    ResolveInfo r = lista.get(k);
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_LAUNCHER);
                    i.setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name));
                    lanzarEnEsquina(i);
                })
                .show();
    }

    private void bloquearPantalla() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Activa «Mostrar sobre otras apps» para Esquina Gafas y vuelve atrás",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        panel.setVisibility(View.GONE);
        Bloqueo.bloquear(this);
    }

    private void abrirOpcionesDesarrollador() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this, "Activa antes las Opciones de desarrollador: Ajustes > Información del dispositivo > "
                    + "toca 7 veces «Número de compilación»", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
        }
    }

    // ---------- Utilidades ----------

    private void pantallaCompleta() {
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView texto(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        return t;
    }

    private LinearLayout fila() {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(6), 0, dp(6));
        return f;
    }

    private Button boton(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(8), 0);
        b.setLayoutParams(lp);
        return b;
    }
}
