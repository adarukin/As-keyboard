package com.adarukin.control;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class Bluetooth {

  static Consumer<String> alEstado;
  static Runnable alConectar;

  private static BluetoothAdapter adaptador;
  private static volatile BluetoothHidDevice hid;
  private static volatile BluetoothDevice host;
  private static String nombreOriginal;

  // estado del teclado y mouse virtuales
  private static int modificadores = 0;
  private static final int[] teclas = new int[6];
  private static int botones = 0;

  // Descriptor HID: teclado (reporte 1) + mouse con rueda (reporte 2)
  private static final int[] DESCRIPTOR = {
      0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01, 0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7,
      0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02, 0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
      0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00, 0xC0,
      0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, 0x02, 0x09, 0x01, 0xA1, 0x00, 0x05, 0x09, 0x19, 0x01, 0x29, 0x03,
      0x15, 0x00, 0x25, 0x01, 0x95, 0x03, 0x75, 0x01, 0x81, 0x02, 0x95, 0x01, 0x75, 0x05, 0x81, 0x01,
      0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
      0xC0, 0xC0
  };

  private static final Map<String, Integer> MODS = new HashMap<>();
  private static final Map<String, Integer> USOS = new HashMap<>();

  static {
    MODS.put("LCTRL", 0x01);
    MODS.put("LSHIFT", 0x02);
    MODS.put("LALT", 0x04);
    MODS.put("LWIN", 0x08);
    MODS.put("RCTRL", 0x10);
    MODS.put("RSHIFT", 0x20);
    MODS.put("RALT", 0x40);
    MODS.put("RWIN", 0x80);

    USOS.put("ENTER", 0x28);
    USOS.put("ESC", 0x29);
    USOS.put("BACKSPACE", 0x2A);
    USOS.put("TAB", 0x2B);
    USOS.put("SPACE", 0x2C);
    USOS.put("MINUS", 0x2D);
    USOS.put("EQUALS", 0x2E);
    USOS.put("LBRACKET", 0x2F);
    USOS.put("RBRACKET", 0x30);
    USOS.put("BACKSLASH", 0x31);
    USOS.put("SEMICOLON", 0x33);
    USOS.put("QUOTE", 0x34);
    USOS.put("BACKQUOTE", 0x35);
    USOS.put("COMMA", 0x36);
    USOS.put("PERIOD", 0x37);
    USOS.put("SLASH", 0x38);
    USOS.put("CAPSLOCK", 0x39);
    USOS.put("PRTSC", 0x46);
    USOS.put("SCRLK", 0x47);
    USOS.put("PAUSE", 0x48);
    USOS.put("INSERT", 0x49);
    USOS.put("HOME", 0x4A);
    USOS.put("PGUP", 0x4B);
    USOS.put("DELETE", 0x4C);
    USOS.put("END", 0x4D);
    USOS.put("PGDN", 0x4E);
    USOS.put("RIGHT", 0x4F);
    USOS.put("LEFT", 0x50);
    USOS.put("DOWN", 0x51);
    USOS.put("UP", 0x52);
    USOS.put("MENU", 0x65);
    USOS.put("ENIE", 0x33);
    USOS.put("ACUTE", 0x2F);
  }

  private static final BluetoothHidDevice.Callback CALLBACK = new BluetoothHidDevice.Callback() {
    @Override
    public void onAppStatusChanged(BluetoothDevice pluggedDevice, boolean registered) {
      BluetoothHidDevice h = hid;
      if (registered && pluggedDevice != null && h != null) {
        h.connect(pluggedDevice);
      }
    }

    @Override
    public void onConnectionStateChanged(BluetoothDevice device, int state) {
      if (state == BluetoothProfile.STATE_CONNECTED) {
        host = device;
        reiniciarEstado();
        aviso("Conectado por Bluetooth a " + nombre(device));
        Runnable r = alConectar;
        if (r != null) {
          r.run();
        }
      } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
        if (device != null && device.equals(host)) {
          host = null;
        }
        reiniciarEstado();
        aviso("Bluetooth desconectado");
      }
    }
  };

  // ---------- Encender y apagar ----------

  static void iniciar(Context contexto) {
    adaptador = BluetoothAdapter.getDefaultAdapter();
    if (adaptador == null) {
      aviso("Este teléfono no tiene Bluetooth");
      return;
    }
    try {
      String actual = adaptador.getName();
      if (!"As-control".equals(actual)) {
        nombreOriginal = actual;
      }
      adaptador.setName("As-control");
    } catch (Exception e) {
      // si no deja cambiar el nombre, sigue igual
    }

    boolean ok = adaptador.getProfileProxy(
        contexto.getApplicationContext(),
        new BluetoothProfile.ServiceListener() {
          @Override
          public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (profile != BluetoothProfile.HID_DEVICE) {
              return;
            }
            hid = (BluetoothHidDevice) proxy;
            byte[] descriptor = new byte[DESCRIPTOR.length];
            for (int i = 0; i < descriptor.length; i++) {
              descriptor[i] = (byte) DESCRIPTOR[i];
            }
            BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
                "As-control", "Teclado y mouse", "As",
                BluetoothHidDevice.SUBCLASS1_COMBO, descriptor);
            boolean registrado = hid.registerApp(
                sdp, null, null, Executors.newSingleThreadExecutor(), CALLBACK);
            aviso(registrado
                ? "Visible como As-control. Búscalo y vincúlalo desde el otro dispositivo."
                : "No se pudo activar el teclado Bluetooth");
          }

          @Override
          public void onServiceDisconnected(int profile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
              hid = null;
              host = null;
            }
          }
        },
        BluetoothProfile.HID_DEVICE);
    if (!ok) {
      aviso("Este teléfono no permite usar el Bluetooth como teclado");
    }
  }

  static void detener() {
    try {
      BluetoothHidDevice h = hid;
      if (h != null) {
        h.unregisterApp();
        adaptador.closeProfileProxy(BluetoothProfile.HID_DEVICE, h);
      }
    } catch (Exception e) {
      // nada
    }
    hid = null;
    host = null;
    try {
      if (adaptador != null && nombreOriginal != null) {
        adaptador.setName(nombreOriginal);
      }
    } catch (Exception e) {
      // nada
    }
    alEstado = null;
    alConectar = null;
  }

  static void conectarA(BluetoothDevice dispositivo) {
    BluetoothHidDevice h = hid;
    if (h == null) {
      aviso("Primero toca Conectar por Bluetooth");
      return;
    }
    h.connect(dispositivo);
    aviso("Conectando a " + nombre(dispositivo) + "...");
  }

  static boolean conectado() {
    return hid != null && host != null;
  }

  // ---------- Traducción de los mensajes a reportes HID ----------

  static void enviar(String linea) {
    String[] p = linea.split("\\|");
    try {
      switch (p[0]) {
        case "K":
          tecla(p[1], p[2].equals("1"));
          break;
        case "M":
          mover(Integer.parseInt(p[1]), Integer.parseInt(p[2]));
          break;
        case "B":
          boton(p[1], p[2].equals("1"));
          break;
        case "S":
          rueda(Integer.parseInt(p[1]));
          break;
        default:
          break;
      }
    } catch (Exception e) {
      // mensaje mal formado: se ignora
    }
  }

  private static void tecla(String id, boolean abajo) {
    Integer mod = MODS.get(id);
    if (mod != null) {
      if (abajo) {
        modificadores |= mod;
      } else {
        modificadores &= ~mod;
      }
      enviarTeclado();
      return;
    }
    int uso = uso(id);
    if (uso == 0) {
      return;
    }
    if (abajo) {
      for (int t : teclas) {
        if (t == uso) {
          return;
        }
      }
      for (int i = 0; i < teclas.length; i++) {
        if (teclas[i] == 0) {
          teclas[i] = uso;
          break;
        }
      }
    } else {
      for (int i = 0; i < teclas.length; i++) {
        if (teclas[i] == uso) {
          teclas[i] = 0;
        }
      }
    }
    enviarTeclado();
  }

  private static int uso(String id) {
    if (id.length() == 1) {
      char c = id.charAt(0);
      if (c >= 'A' && c <= 'Z') {
        return 0x04 + (c - 'A');
      }
      if (c >= '1' && c <= '9') {
        return 0x1E + (c - '1');
      }
      if (c == '0') {
        return 0x27;
      }
    }
    if (id.length() >= 2 && id.charAt(0) == 'F') {
      try {
        int n = Integer.parseInt(id.substring(1));
        if (n >= 1 && n <= 12) {
          return 0x3A + n - 1;
        }
      } catch (Exception e) {
        // no era una tecla F
      }
    }
    Integer u = USOS.get(id);
    return u == null ? 0 : u;
  }

  private static void enviarTeclado() {
    byte[] d = new byte[8];
    d[0] = (byte) modificadores;
    for (int i = 0; i < 6; i++) {
      d[2 + i] = (byte) teclas[i];
    }
    enviarReporte(1, d);
  }

  private static void mover(int dx, int dy) {
    while (dx != 0 || dy != 0) {
      int sx = Math.max(-127, Math.min(127, dx));
      int sy = Math.max(-127, Math.min(127, dy));
      enviarReporte(2, new byte[]{(byte) botones, (byte) sx, (byte) sy, 0});
      dx -= sx;
      dy -= sy;
    }
  }

  private static void boton(String cual, boolean abajo) {
    int bit = cual.equals("L") ? 1 : cual.equals("R") ? 2 : 0;
    if (bit == 0) {
      return;
    }
    if (abajo) {
      botones |= bit;
    } else {
      botones &= ~bit;
    }
    enviarReporte(2, new byte[]{(byte) botones, 0, 0, 0});
  }

  private static void rueda(int pasos) {
    // en nuestros mensajes positivo = bajar; en HID positivo = subir
    int w = Math.max(-127, Math.min(127, -pasos));
    enviarReporte(2, new byte[]{(byte) botones, 0, 0, (byte) w});
  }

  private static void enviarReporte(int id, byte[] datos) {
    BluetoothHidDevice h = hid;
    BluetoothDevice d = host;
    if (h != null && d != null) {
      h.sendReport(d, id, datos);
    }
  }

  private static void reiniciarEstado() {
    modificadores = 0;
    botones = 0;
    for (int i = 0; i < teclas.length; i++) {
      teclas[i] = 0;
    }
  }

  private static void aviso(String texto) {
    Consumer<String> c = alEstado;
    if (c != null) {
      c.accept(texto);
    }
  }

  private static String nombre(BluetoothDevice d) {
    String n = null;
    try {
      n = d.getName();
    } catch (Exception e) {
      // nada
    }
    return n != null ? n : d.getAddress();
  }
}
