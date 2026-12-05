package com.adarukin.receptor;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

public class ServicioRemoto extends AccessibilityService {

  private WindowManager wm;
  private VistaCursor vistaCursor;
  private View vigilante;

  private float x = 300;
  private float y = 600;
  private boolean visible = false;

  private long ultimoGesto = 0;
  private boolean gestoEnCurso = false;
  private int scrollPendiente = 0;

  private boolean shift, ctrl, alt, mayusculas;
  private boolean izqAbajo;
  private long izqDesde;
  private float izqX, izqY;

  private final GestureResultCallback callbackGesto = new GestureResultCallback() {
    @Override
    public void onCompleted(GestureDescription g) {
      gestoEnCurso = false;
      seguirScroll();
    }

    @Override
    public void onCancelled(GestureDescription g) {
      gestoEnCurso = false;
      seguirScroll();
    }
  };

  // ---------- Ciclo de vida ----------

  @Override
  protected void onServiceConnected() {
    super.onServiceConnected();
    wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    DisplayMetrics dm = getResources().getDisplayMetrics();
    x = dm.widthPixels / 2f;
    y = dm.heightPixels / 2f;
    crearVistas();
    Remoto.servicio = this;
  }

  @Override
  public boolean onUnbind(Intent intent) {
    Remoto.servicio = null;
    quitarVistas();
    return super.onUnbind(intent);
  }

  @Override
  public void onAccessibilityEvent(AccessibilityEvent event) {
    // no se necesita
  }

  @Override
  public void onInterrupt() {
    // no se necesita
  }

  // ---------- Cursor en pantalla ----------

  private class VistaCursor extends View {
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path flecha = new Path();

    VistaCursor(Context c) {
      super(c);
      float d = c.getResources().getDisplayMetrics().density * 1.2f;
      relleno.setColor(Color.WHITE);
      relleno.setStyle(Paint.Style.FILL);
      borde.setColor(Color.BLACK);
      borde.setStyle(Paint.Style.STROKE);
      borde.setStrokeWidth(1.5f * d);
      flecha.moveTo(0, 0);
      flecha.lineTo(0, 17 * d);
      flecha.lineTo(4.5f * d, 13 * d);
      flecha.lineTo(8 * d, 20 * d);
      flecha.lineTo(11 * d, 18.5f * d);
      flecha.lineTo(7.5f * d, 11.5f * d);
      flecha.lineTo(13 * d, 11.5f * d);
      flecha.close();
    }

    @Override
    protected void onDraw(Canvas c) {
      int[] loc = new int[2];
      getLocationOnScreen(loc);
      c.save();
      c.translate(x - loc[0], y - loc[1]);
      c.drawPath(flecha, relleno);
      c.drawPath(flecha, borde);
      c.restore();
    }
  }

  private void crearVistas() {
    int tipo = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;

    vistaCursor = new VistaCursor(this);
    WindowManager.LayoutParams p = new WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        tipo,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT);
    if (Build.VERSION.SDK_INT >= 28) {
      p.layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
    }
    wm.addView(vistaCursor, p);
    vistaCursor.setVisibility(View.INVISIBLE);

    // ventana de 1 píxel que avisa cuando alguien toca la pantalla real
    vigilante = new View(this);
    vigilante.setOnTouchListener((v, e) -> {
      if (e.getAction() == MotionEvent.ACTION_OUTSIDE) {
        alToqueReal();
      }
      return false;
    });
    WindowManager.LayoutParams q = new WindowManager.LayoutParams(
        1, 1, tipo,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT);
    q.gravity = Gravity.TOP | Gravity.START;
    wm.addView(vigilante, q);
  }

  private void quitarVistas() {
    try {
      if (vistaCursor != null) {
        wm.removeView(vistaCursor);
      }
      if (vigilante != null) {
        wm.removeView(vigilante);
      }
    } catch (Exception e) {
      // nada
    }
    vistaCursor = null;
    vigilante = null;
  }

  private void mostrar() {
    if (!visible) {
      visible = true;
      vistaCursor.setVisibility(View.VISIBLE);
    }
    vistaCursor.invalidate();
  }

  private void ocultar() {
    if (visible && vistaCursor != null) {
      visible = false;
      vistaCursor.setVisibility(View.INVISIBLE);
    }
  }

  private void alToqueReal() {
    // si el toque lo hizo este mismo servicio, se ignora
    if (SystemClock.uptimeMillis() - ultimoGesto < 600) {
      return;
    }
    ocultar();
  }

  // ---------- Mensajes del Control ----------

  void manejar(String linea) {
    if (vistaCursor == null) {
      return;
    }
    String[] p = linea.split("\\|");
    try {
      switch (p[0]) {
        case "C":
          mostrar();
          break;
        case "M":
          mover(Integer.parseInt(p[1]), Integer.parseInt(p[2]));
          break;
        case "B":
          boton(p[1], p[2].equals("1"));
          break;
        case "S":
          scroll(Integer.parseInt(p[1]));
          break;
        case "K":
          tecla(p[1], p[2].equals("1"));
          break;
        default:
          break;
      }
    } catch (Exception e) {
      // mensaje mal formado: se ignora
    }
  }

  private void mover(int dx, int dy) {
    x += dx;
    y += dy;
    int w = vistaCursor.getWidth();
    int h = vistaCursor.getHeight();
    if (w > 0) {
      x = Math.max(0, Math.min(x, w - 1));
    }
    if (h > 0) {
      y = Math.max(0, Math.min(y, h - 1));
    }
    mostrar();
  }

  // ---------- Botones y gestos ----------

  private void boton(String cual, boolean abajo) {
    mostrar();
    if (cual.equals("L")) {
      if (abajo) {
        izqAbajo = true;
        izqDesde = SystemClock.uptimeMillis();
        izqX = x;
        izqY = y;
      } else if (izqAbajo) {
        izqAbajo = false;
        long dur = SystemClock.uptimeMillis() - izqDesde;
        float dist = (float) Math.hypot(x - izqX, y - izqY);
        if (dist > 25) {
          gesto(izqX, izqY, x, y, Math.max(150, Math.min(dur, 1500)));
        } else if (dur >= 450) {
          gesto(x, y, x, y, Math.min(dur, 1500));
        } else {
          gesto(x, y, x, y, 50);
        }
      }
    } else if (cual.equals("R") && !abajo) {
      gesto(x, y, x, y, 700);
    }
  }

  private boolean ocupado() {
    return gestoEnCurso && SystemClock.uptimeMillis() - ultimoGesto < 3000;
  }

  private void gesto(float x1, float y1, float x2, float y2, long duracion) {
    Path ruta = new Path();
    ruta.moveTo(x1, y1);
    if (x1 != x2 || y1 != y2) {
      ruta.lineTo(x2, y2);
    }
    GestureDescription.Builder gb = new GestureDescription.Builder();
    gb.addStroke(new GestureDescription.StrokeDescription(ruta, 0, Math.max(1, duracion)));
    ultimoGesto = SystemClock.uptimeMillis();
    gestoEnCurso = true;
    boolean ok = dispatchGesture(gb.build(), callbackGesto, null);
    if (!ok) {
      gestoEnCurso = false;
    }
  }

  private void scroll(int pasos) {
    mostrar();
    scrollPendiente += pasos;
    seguirScroll();
  }

  private void seguirScroll() {
    if (scrollPendiente == 0 || ocupado() || vistaCursor == null) {
      return;
    }
    int pasos = Math.max(-8, Math.min(8, scrollPendiente));
    scrollPendiente -= pasos;
    float dist = pasos * 90f;
    float h = vistaCursor.getHeight() > 0 ? vistaCursor.getHeight() - 1 : 2000;
    // pasos > 0 = bajar en la página = el dedo sube
    float y1 = Math.max(0, Math.min(y + dist / 2, h));
    float y2 = Math.max(0, Math.min(y - dist / 2, h));
    gesto(x, y1, x, y2, 200);
  }

  // ---------- Teclado ----------

  private void tecla(String id, boolean abajo) {
    switch (id) {
      case "LSHIFT":
      case "RSHIFT":
        shift = abajo;
        return;
      case "LCTRL":
      case "RCTRL":
        ctrl = abajo;
        return;
      case "LALT":
      case "RALT":
        alt = abajo;
        return;
      default:
        break;
    }
    if (!abajo) {
      return;
    }
    switch (id) {
      case "CAPSLOCK":
        mayusculas = !mayusculas;
        return;
      case "ESC":
        performGlobalAction(GLOBAL_ACTION_BACK);
        return;
      case "LWIN":
      case "RWIN":
        performGlobalAction(GLOBAL_ACTION_HOME);
        return;
      case "MENU":
        performGlobalAction(GLOBAL_ACTION_RECENTS);
        return;
      case "PRTSC":
        if (Build.VERSION.SDK_INT >= 28) {
          performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);
        }
        return;
      case "PGUP":
        scroll(-6);
        return;
      case "PGDN":
        scroll(6);
        return;
      case "TAB":
        if (alt) {
          performGlobalAction(GLOBAL_ACTION_RECENTS);
        }
        return;
      default:
        break;
    }
    editar(id);
  }

  private void editar(String id) {
    AccessibilityNodeInfo raiz = getRootInActiveWindow();
    if (raiz == null) {
      return;
    }
    AccessibilityNodeInfo foco = raiz.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
    if (foco == null || !foco.isEditable()) {
      return;
    }

    CharSequence cs = foco.getText();
    String texto = (cs == null || foco.isShowingHintText()) ? "" : cs.toString();
    int ini = foco.getTextSelectionStart();
    int fin = foco.getTextSelectionEnd();
    if (ini < 0 || fin < 0) {
      ini = texto.length();
      fin = ini;
    }
    if (ini > fin) {
      int t = ini;
      ini = fin;
      fin = t;
    }
    ini = Math.min(ini, texto.length());
    fin = Math.min(fin, texto.length());

    if (ctrl) {
      switch (id) {
        case "A":
          seleccionar(foco, 0, texto.length());
          break;
        case "C":
          foco.performAction(AccessibilityNodeInfo.ACTION_COPY);
          break;
        case "V":
          foco.performAction(AccessibilityNodeInfo.ACTION_PASTE);
          break;
        case "X":
          foco.performAction(AccessibilityNodeInfo.ACTION_CUT);
          break;
        default:
          break;
      }
      return;
    }
    if (alt) {
      return;
    }

    switch (id) {
      case "BACKSPACE":
        if (ini != fin) {
          reemplazar(foco, texto, ini, fin, "");
        } else if (ini > 0) {
          reemplazar(foco, texto, ini - 1, ini, "");
        }
        return;
      case "DELETE":
        if (ini != fin) {
          reemplazar(foco, texto, ini, fin, "");
        } else if (ini < texto.length()) {
          reemplazar(foco, texto, ini, ini + 1, "");
        }
        return;
      case "LEFT": {
        int c = (ini != fin) ? ini : Math.max(0, ini - 1);
        seleccionar(foco, c, c);
        return;
      }
      case "RIGHT": {
        int c = (ini != fin) ? fin : Math.min(texto.length(), fin + 1);
        seleccionar(foco, c, c);
        return;
      }
      case "HOME": {
        int c = texto.lastIndexOf('\n', ini - 1) + 1;
        seleccionar(foco, c, c);
        return;
      }
      case "END": {
        int idx = texto.indexOf('\n', fin);
        int c = idx < 0 ? texto.length() : idx;
        seleccionar(foco, c, c);
        return;
      }
      case "ENTER":
        if (foco.isMultiLine()) {
          reemplazar(foco, texto, ini, fin, "\n");
        } else if (Build.VERSION.SDK_INT >= 30) {
          foco.performAction(
              AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
        }
        return;
      default:
        break;
    }

    String c = caracter(id);
    if (c != null) {
      reemplazar(foco, texto, ini, fin, c);
    }
  }

  private String caracter(String id) {
    if (id.length() == 1 && Character.isLetter(id.charAt(0))) {
      boolean may = shift ^ mayusculas;
      return may ? id : id.toLowerCase();
    }
    if (id.length() == 1 && Character.isDigit(id.charAt(0))) {
      if (!shift) {
        return id;
      }
      return String.valueOf(")!@#$%^&*(".charAt(id.charAt(0) - '0'));
    }
    switch (id) {
      case "SPACE":
        return " ";
      case "BACKQUOTE":
        return shift ? "~" : "`";
      case "MINUS":
        return shift ? "_" : "-";
      case "EQUALS":
        return shift ? "+" : "=";
      case "LBRACKET":
        return shift ? "{" : "[";
      case "RBRACKET":
        return shift ? "}" : "]";
      case "BACKSLASH":
        return shift ? "|" : "\\";
      case "SEMICOLON":
        return shift ? ":" : ";";
      case "QUOTE":
        return shift ? "\"" : "'";
      case "COMMA":
        return shift ? "<" : ",";
      case "PERIOD":
        return shift ? ">" : ".";
      case "SLASH":
        return shift ? "?" : "/";
      default:
        return null;
    }
  }

  private void reemplazar(AccessibilityNodeInfo foco, String texto, int ini, int fin, String nuevo) {
    String resultado = texto.substring(0, ini) + nuevo + texto.substring(fin);
    Bundle a = new Bundle();
    a.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, resultado);
    foco.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, a);
    int cursor = ini + nuevo.length();
    seleccionar(foco, cursor, cursor);
  }

  private void seleccionar(AccessibilityNodeInfo foco, int ini, int fin) {
    Bundle a = new Bundle();
    a.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, ini);
    a.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, fin);
    foco.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, a);
  }
}
