package com.adarukin.control;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TecladoActivity extends Activity {

  private static final float SENSIBILIDAD = 2.0f;      // velocidad del cursor
  private static final int COLOR_FONDO = 0xFF101418;
  private static final int COLOR_TECLA = 0xFF2A323B;
  private static final int COLOR_PULSADA = 0xFF22C55E;
  private static final int COLOR_PAD = 0xFF1B2128;
  private static final float ESPACIO_BLOQUES = 0.35f;
  private static final List<String> MODIFICADORES =
      Arrays.asList("LSHIFT", "RSHIFT", "LCTRL", "RCTRL", "LALT", "RALT", "LWIN", "RWIN");

  // modificadores activados (Shift, Ctrl, Alt, Win): se sueltan solos tras la siguiente tecla
  private final Map<String, TextView> activos = new HashMap<>();
  private final java.util.Set<String> sostenidos = new java.util.HashSet<>();
  private boolean teclaDuranteSostenido = false;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    ocultarBarras();
    setContentView(construirPantalla());
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) {
      ocultarBarras();
    }
  }

  @Override
  protected void onPause() {
    super.onPause();
    sostenidos.clear();
    for (TextView t : activos.values()) {
      estilo(t, false);
    }
    activos.clear();
    for (String id : MODIFICADORES) {
      Conexion.enviar("K|" + id + "|0");
    }
  }

  private void ocultarBarras() {
    getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
  }

  // ---------- Construcción de la pantalla ----------

  private View construirPantalla() {
    LinearLayout raiz = new LinearLayout(this);
    raiz.setOrientation(LinearLayout.HORIZONTAL);
    raiz.setBackgroundColor(COLOR_FONDO);
    raiz.setPadding(dp(6), dp(6), dp(6), dp(6));

    // ----- Lado izquierdo: teclado -----
    LinearLayout izq = new LinearLayout(this);
    izq.setOrientation(LinearLayout.VERTICAL);
    raiz.addView(izq, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 18.35f));

    String[] numeros = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
    String[] letras2 = {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"};
    String[] letras3 = {"A", "S", "D", "F", "G", "H", "J", "K", "L"};
    String[] letras4 = {"Z", "X", "C", "V", "B", "N", "M"};

    // Fila 0: Esc, F1-F12, PrtSc, ScrLk, Pause
    LinearLayout f0 = fila(izq);
    k(f0, "Esc", "ESC");
    esp(f0, 1f);
    for (int i = 1; i <= 4; i++) k(f0, "F" + i, "F" + i);
    esp(f0, 0.5f);
    for (int i = 5; i <= 8; i++) k(f0, "F" + i, "F" + i);
    esp(f0, 0.5f);
    for (int i = 9; i <= 12; i++) k(f0, "F" + i, "F" + i);
    esp(f0, ESPACIO_BLOQUES);
    k(f0, "PrtSc", "PRTSC");
    k(f0, "ScrLk", "SCRLK");
    k(f0, "Pause", "PAUSE");

    // Fila 1: números
    LinearLayout f1 = fila(izq);
    k(f1, "`", "BACKQUOTE");
    for (String n : numeros) k(f1, n, n);
    k(f1, "-", "MINUS");
    k(f1, "=", "EQUALS");
    k(f1, "Backspace", "BACKSPACE", 2f);
    esp(f1, ESPACIO_BLOQUES);
    k(f1, "Ins", "INSERT");
    k(f1, "Home", "HOME");
    k(f1, "PgUp", "PGUP");

    // Fila 2: QWERTY
    LinearLayout f2 = fila(izq);
    k(f2, "Tab", "TAB", 1.5f);
    for (String l : letras2) k(f2, l, l);
    k(f2, "[", "LBRACKET");
    k(f2, "]", "RBRACKET");
    k(f2, "\\", "BACKSLASH", 1.5f);
    esp(f2, ESPACIO_BLOQUES);
    k(f2, "Del", "DELETE");
    k(f2, "End", "END");
    k(f2, "PgDn", "PGDN");

    // Fila 3: ASDF
    LinearLayout f3 = fila(izq);
    k(f3, "Caps", "CAPSLOCK", 1.75f);
    for (String l : letras3) k(f3, l, l);
    k(f3, ";", "SEMICOLON");
    k(f3, "'", "QUOTE");
    k(f3, "Enter", "ENTER", 2.25f);
    esp(f3, ESPACIO_BLOQUES);
    k(f3, "´", "ACUTE");
    k(f3, "Ñ", "ENIE");
    esp(f3, 1f);

    // Fila 4: ZXCV
    LinearLayout f4 = fila(izq);
    k(f4, "Shift", "LSHIFT", 2.25f);
    for (String l : letras4) k(f4, l, l);
    k(f4, ",", "COMMA");
    k(f4, ".", "PERIOD");
    k(f4, "/", "SLASH");
    k(f4, "Shift", "RSHIFT", 2.75f);
    esp(f4, ESPACIO_BLOQUES);
    esp(f4, 1f);
    k(f4, "▲", "UP");
    esp(f4, 1f);

    // Fila 5: Ctrl, Win, Alt, Espacio...
    LinearLayout f5 = fila(izq);
    k(f5, "Ctrl", "LCTRL", 1.25f);
    k(f5, "Win", "LWIN", 1.25f);
    k(f5, "Alt", "LALT", 1.25f);
    k(f5, "Espacio", "SPACE", 6.25f);
    k(f5, "Alt", "RALT", 1.25f);
    k(f5, "Win", "RWIN", 1.25f);
    k(f5, "Menú", "MENU", 1.25f);
    k(f5, "Ctrl", "RCTRL", 1.25f);
    esp(f5, ESPACIO_BLOQUES);
    k(f5, "◀", "LEFT");
    k(f5, "▼", "DOWN");
    k(f5, "▶", "RIGHT");

    // ----- Lado derecho: touchpad + L/R + deslizador -----
    LinearLayout der = new LinearLayout(this);
    der.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams lpDer =
        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 4.9f);
    lpDer.setMargins(dp(6), 0, 0, 0);
    raiz.addView(der, lpDer);

    LinearLayout columna = new LinearLayout(this);
    columna.setOrientation(LinearLayout.VERTICAL);
    der.addView(columna, lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

    TextView pad = new TextView(this);
    pad.setText("TOUCHPAD");
    pad.setGravity(Gravity.CENTER);
    pad.setTextColor(0xFF556677);
    pad.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
    GradientDrawable fondoPad = new GradientDrawable();
    fondoPad.setCornerRadius(dp(8));
    fondoPad.setColor(COLOR_PAD);
    pad.setBackground(fondoPad);
    pad.setOnTouchListener(new Touchpad());
    columna.addView(pad, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 5f));

    LinearLayout botones = new LinearLayout(this);
    botones.setOrientation(LinearLayout.HORIZONTAL);
    columna.addView(botones, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    botones.addView(botonRaton("L", "L"), lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    botones.addView(botonRaton("R", "R"), lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

    TextView desl = new TextView(this);
    desl.setText("▲\n⋮\n▼");
    desl.setGravity(Gravity.CENTER);
    desl.setTextColor(0xFF8899AA);
    desl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
    GradientDrawable fondoDesl = new GradientDrawable();
    fondoDesl.setCornerRadius(dp(8));
    fondoDesl.setColor(COLOR_PAD);
    desl.setBackground(fondoDesl);
    desl.setOnTouchListener(new Deslizador());
    der.addView(desl, lp(dp(44), ViewGroup.LayoutParams.MATCH_PARENT, 0f));

    return raiz;
  }

  // ---------- Ayudas para construir ----------

  private LinearLayout fila(LinearLayout padre) {
    LinearLayout f = new LinearLayout(this);
    f.setOrientation(LinearLayout.HORIZONTAL);
    padre.addView(f, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    return f;
  }

  private void esp(LinearLayout fila, float peso) {
    fila.addView(new View(this), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, peso));
  }

  private LinearLayout.LayoutParams lp(int ancho, int alto, float peso) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ancho, alto, peso);
    p.setMargins(dp(2), dp(2), dp(2), dp(2));
    return p;
  }

  private int dp(int valor) {
    return (int) TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, valor, getResources().getDisplayMetrics());
  }

  private TextView nuevaTecla(String texto) {
    TextView t = new TextView(this);
    t.setText(texto);
    t.setGravity(Gravity.CENTER);
    t.setTextColor(Color.WHITE);
    t.setSingleLine(true);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, texto.length() > 2 ? 9 : 13);
    estilo(t, false);
    return t;
  }

  private void estilo(View v, boolean pulsada) {
    GradientDrawable g = new GradientDrawable();
    g.setCornerRadius(dp(5));
    g.setColor(pulsada ? COLOR_PULSADA : COLOR_TECLA);
    v.setBackground(g);
  }

  private void k(LinearLayout fila, String texto, String id) {
    k(fila, texto, id, 1f);
  }

  private void k(LinearLayout fila, String texto, String id, float peso) {
    TextView t = nuevaTecla(texto);
    if (MODIFICADORES.contains(id)) {
      t.setOnTouchListener(modificador(t, id));
    } else {
      t.setOnTouchListener(normal(t, id));
    }
    fila.addView(t, lp(0, ViewGroup.LayoutParams.MATCH_PARENT, peso));
  }

  // ---------- Teclas ----------

  private View.OnTouchListener normal(final TextView t, final String id) {
    return (v, e) -> {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          if (!sostenidos.isEmpty()) {
            teclaDuranteSostenido = true;
          }
          estilo(t, true);
          Conexion.enviar("K|" + id + "|1");
          return true;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
          estilo(t, false);
          Conexion.enviar("K|" + id + "|0");
          soltarModificadores();
          return true;
      }
      return true;
    };
  }

  private View.OnTouchListener modificador(final TextView t, final String id) {
    return new View.OnTouchListener() {
      long inicio;
      boolean yaActivo;

      @Override
      public boolean onTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
          case MotionEvent.ACTION_DOWN:
            if (sostenidos.isEmpty()) {
              teclaDuranteSostenido = false;
            }
            inicio = SystemClock.uptimeMillis();
            yaActivo = activos.containsKey(id);
            sostenidos.add(id);
            estilo(t, true);
            if (!yaActivo) {
              Conexion.enviar("K|" + id + "|1");
            }
            return true;
          case MotionEvent.ACTION_UP:
          case MotionEvent.ACTION_CANCEL:
            sostenidos.remove(id);
            boolean corto = e.getActionMasked() == MotionEvent.ACTION_UP
                && SystemClock.uptimeMillis() - inicio < 300
                && !teclaDuranteSostenido;
            if (yaActivo) {
              activos.remove(id);
              estilo(t, false);
              Conexion.enviar("K|" + id + "|0");
            } else if (corto) {
              activos.put(id, t);
            } else {
              estilo(t, false);
              Conexion.enviar("K|" + id + "|0");
            }
            return true;
        }
        return true;
      }
    };
  }

  private void soltarModificadores() {
    java.util.Iterator<Map.Entry<String, TextView>> it = activos.entrySet().iterator();
    while (it.hasNext()) {
      Map.Entry<String, TextView> en = it.next();
      if (sostenidos.contains(en.getKey())) {
        continue;
      }
      estilo(en.getValue(), false);
      Conexion.enviar("K|" + en.getKey() + "|0");
      it.remove();
    }
  }

  // ---------- Botones del mouse ----------

  private TextView botonRaton(String texto, final String cual) {
    final TextView t = nuevaTecla(texto);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
    t.setOnTouchListener((v, e) -> {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          estilo(t, true);
          Conexion.enviar("B|" + cual + "|1");
          return true;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
          estilo(t, false);
          Conexion.enviar("B|" + cual + "|0");
          return true;
      }
      return true;
    });
    return t;
  }

  // ---------- Touchpad ----------

  private class Touchpad implements View.OnTouchListener {
    float ultimoX, ultimoY, pendienteX, pendienteY, recorrido;
    long inicio, ultimoEnvio;

    @Override
    public boolean onTouch(View v, MotionEvent e) {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          ultimoX = e.getX();
          ultimoY = e.getY();
          pendienteX = 0;
          pendienteY = 0;
          recorrido = 0;
          inicio = SystemClock.uptimeMillis();
          Conexion.enviar("C|1");
          return true;
        case MotionEvent.ACTION_MOVE: {
          float dx = e.getX() - ultimoX;
          float dy = e.getY() - ultimoY;
          ultimoX = e.getX();
          ultimoY = e.getY();
          recorrido += Math.abs(dx) + Math.abs(dy);
          pendienteX += dx * SENSIBILIDAD;
          pendienteY += dy * SENSIBILIDAD;
          long ahora = SystemClock.uptimeMillis();
          if (ahora - ultimoEnvio >= 12) {
            enviarMovimiento();
            ultimoEnvio = ahora;
          }
          return true;
        }
        case MotionEvent.ACTION_UP:
          enviarMovimiento();
          // toque rápido sin mover = clic izquierdo
          if (recorrido < dp(8) && SystemClock.uptimeMillis() - inicio < 220) {
            Conexion.enviar("B|L|1");
            Conexion.enviar("B|L|0");
          }
          return true;
        case MotionEvent.ACTION_CANCEL:
          enviarMovimiento();
          return true;
      }
      return true;
    }

    private void enviarMovimiento() {
      int ix = (int) pendienteX;
      int iy = (int) pendienteY;
      if (ix != 0 || iy != 0) {
        Conexion.enviar("M|" + ix + "|" + iy);
        pendienteX -= ix;
        pendienteY -= iy;
      }
    }
  }

  // ---------- Deslizador de scroll ----------

  private class Deslizador implements View.OnTouchListener {
    float ultimoY, acumulado;

    @Override
    public boolean onTouch(View v, MotionEvent e) {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          ultimoY = e.getY();
          acumulado = 0;
          return true;
        case MotionEvent.ACTION_MOVE: {
          acumulado += e.getY() - ultimoY;
          ultimoY = e.getY();
          int paso = dp(18);
          int pasos = (int) (acumulado / paso);
          if (pasos != 0) {
            Conexion.enviar("S|" + pasos);
            acumulado -= pasos * paso;
          }
          return true;
        }
      }
      return true;
    }
  }
}
