package com.adarukin.control;

import java.io.PrintWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Conexion {
  static volatile PrintWriter salida;
  private static final ExecutorService hilo = Executors.newSingleThreadExecutor();

  static void enviar(final String linea) {
    hilo.execute(() -> {
      if (Bluetooth.conectado()) {
        Bluetooth.enviar(linea);
        return;
      }
      PrintWriter o = salida;
      if (o != null) {
        o.println(linea);
      }
    });
  }
}
