package com.adarukin.receptor;

import android.os.Handler;
import android.os.Looper;

public class Remoto {
  static volatile ServicioRemoto servicio;
  private static final Handler principal = new Handler(Looper.getMainLooper());

  static void procesar(final String linea) {
    principal.post(() -> {
      ServicioRemoto s = servicio;
      if (s != null) {
        s.manejar(linea);
      }
    });
  }
}
