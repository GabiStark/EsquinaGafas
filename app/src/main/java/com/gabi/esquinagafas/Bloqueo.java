package com.gabi.esquinagafas;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Capa transparente que cubre toda la pantalla y se traga los toques.
 * Se desbloquea tocando las 4 esquinas en orden: ↖ arriba-izq, ↗ arriba-der,
 * ↘ abajo-der, ↙ abajo-izq, en menos de 6 segundos.
 */
public final class Bloqueo {

    private static FrameLayout capa;
    private static TextView pista;
    private static int paso = 0;          // cuántas esquinas seguidas lleva bien
    private static long inicio = 0;
    private static int toquesFallidos = 0;
    private static final Handler h = new Handler(Looper.getMainLooper());

    private Bloqueo() { }

    public static boolean activo() { return capa != null; }

    public static void bloquear(Context ctx) {
        if (capa != null) return;
        Context app = ctx.getApplicationContext();
        WindowManager wm = app.getSystemService(WindowManager.class);

        capa = new FrameLayout(app);
        capa.setBackgroundColor(Color.TRANSPARENT);

        pista = new TextView(app);
        pista.setText("Pantalla bloqueada\nPara desbloquear toca las 4 esquinas en orden:\n↖  ↗  ↘  ↙");
        pista.setTextColor(Color.parseColor("#99FFFFFF"));
        pista.setTextSize(14);
        pista.setGravity(Gravity.CENTER);
        pista.setVisibility(android.view.View.GONE);
        capa.addView(pista, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        capa.setOnTouchListener((v, e) -> {
            int accion = e.getActionMasked();
            if (accion == MotionEvent.ACTION_DOWN || accion == MotionEvent.ACTION_POINTER_DOWN) {
                if (e.getPointerCount() > 1) { reiniciar(); return true; } // varios dedos = bolsillo
                int i = e.getActionIndex();
                procesar(app, esquina(e.getX(i), e.getY(i), v.getWidth(), v.getHeight()));
            }
            return true; // nunca deja pasar el toque
        });

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE        // los botones de volumen siguen funcionando
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.gravity = Gravity.TOP | Gravity.START;
        try {
            wm.addView(capa, lp);
            reiniciar();
            toquesFallidos = 0;
            Toast.makeText(app, "Pantalla bloqueada. Desbloquear: toca las 4 esquinas en orden ↖ ↗ ↘ ↙",
                    Toast.LENGTH_LONG).show();
        } catch (Exception ex) {
            capa = null;
            Toast.makeText(app, "No se pudo bloquear: falta el permiso «Mostrar sobre otras apps»",
                    Toast.LENGTH_LONG).show();
        }
    }

    public static void desbloquear(Context ctx) {
        if (capa == null) return;
        try {
            ctx.getApplicationContext().getSystemService(WindowManager.class).removeView(capa);
        } catch (Exception ignored) { }
        capa = null;
        h.removeCallbacksAndMessages(null);
        Toast.makeText(ctx.getApplicationContext(), "Pantalla desbloqueada", Toast.LENGTH_SHORT).show();
    }

    // 0 = ↖, 1 = ↗, 2 = ↘, 3 = ↙, -1 = ninguna esquina
    private static int esquina(float x, float y, int w, int h) {
        float zx = w * 0.18f, zy = h * 0.22f;
        boolean izq = x < zx, der = x > w - zx, arr = y < zy, aba = y > h - zy;
        if (arr && izq) return 0;
        if (arr && der) return 1;
        if (aba && der) return 2;
        if (aba && izq) return 3;
        return -1;
    }

    private static void procesar(Context app, int esq) {
        long ahora = SystemClock.uptimeMillis();
        if (paso > 0 && ahora - inicio > 6000) reiniciar();

        if (esq == paso) {
            if (paso == 0) inicio = ahora;
            paso++;
            if (paso == 4) { desbloquear(app); return; }
        } else if (esq == 0) {
            paso = 1;               // empezar de nuevo desde ↖
            inicio = ahora;
        } else {
            reiniciar();
            toquesFallidos++;
            if (toquesFallidos >= 3) { mostrarPista(); toquesFallidos = 0; }
        }
    }

    private static void reiniciar() { paso = 0; inicio = 0; }

    private static long ultimaPista = 0;

    private static void mostrarPista() {
        if (pista == null) return;
        long ahora = SystemClock.uptimeMillis();
        if (ahora - ultimaPista < 30000) return; // como mucho una vez cada 30 s (bolsillo)
        ultimaPista = ahora;
        pista.setVisibility(android.view.View.VISIBLE);
        h.removeCallbacksAndMessages(null);
        h.postDelayed(() -> { if (pista != null) pista.setVisibility(android.view.View.GONE); }, 2500);
    }
}
