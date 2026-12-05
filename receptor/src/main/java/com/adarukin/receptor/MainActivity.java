package com.adarukin.receptor;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import android.content.Intent;
import android.provider.Settings;

public class MainActivity extends Activity {

  static class Cliente {
    String nombre;
    String ip;
    Socket socket;
    PrintWriter salida;

    @Override
    public String toString() {
      return nombre + "  —  " + ip;
    }
  }

  private TextView textoIp;
  private TextView estado;
  private EditText campoPuerto;
  private Button botonServidor;
  private Button botonAccesibilidad;
  private SharedPreferences prefs;
  private final ArrayList<Cliente> clientes = new ArrayList<>();
  private ArrayAdapter<Cliente> adaptador;
  private volatile ServerSocket servidor;
  private volatile boolean activo = false;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    setContentView(R.layout.activity_main);

    prefs = getSharedPreferences("receptor", MODE_PRIVATE);
    textoIp = findViewById(R.id.textoIp);
    estado = findViewById(R.id.estado);
    campoPuerto = findViewById(R.id.campoPuerto);
    botonServidor = findViewById(R.id.botonServidor);
    botonAccesibilidad = findViewById(R.id.botonAccesibilidad);
    botonAccesibilidad.setOnClickListener(
        v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    ListView lista = findViewById(R.id.lista);

    campoPuerto.setText(prefs.getString("puerto", "8080"));
    textoIp.setText("IP de este teléfono:\n" + obtenerIps());

    adaptador = new ArrayAdapter<Cliente>(this, android.R.layout.simple_list_item_1, clientes) {
      @Override
      public View getView(int pos, View v, ViewGroup parent) {
        TextView t = (TextView) super.getView(pos, v, parent);
        t.setTextColor(0xFFFFFFFF);
        return t;
      }
    };
    lista.setAdapter(adaptador);

    lista.setOnItemClickListener((padre, vista, pos, id) -> {
      final Cliente c = clientes.get(pos);
      new Thread(() -> c.salida.println("ACEPTADO")).start();
      estado.setText("Conexión aceptada con " + c.nombre);
    });

    botonServidor.setOnClickListener(v -> {
      if (activo) {
        detener();
      } else {
        iniciar();
      }
    });
  }

  private void iniciar() {
    int p;
    try {
      p = Integer.parseInt(campoPuerto.getText().toString().trim());
    } catch (Exception e) {
      estado.setText("Puerto no válido");
      return;
    }
    if (p < 1024 || p > 65535) {
      estado.setText("Usa un puerto entre 1024 y 65535");
      return;
    }
    final int puerto = p;
    prefs.edit().putString("puerto", String.valueOf(puerto)).apply();
    textoIp.setText("IP de este teléfono:\n" + obtenerIps());
    botonServidor.setEnabled(false);

    new Thread(() -> {
      try {
        servidor = new ServerSocket(puerto);
      } catch (Exception e) {
        runOnUiThread(() -> {
          estado.setText("No se pudo abrir el puerto " + puerto + " (¿está en uso?)");
          botonServidor.setEnabled(true);
        });
        return;
      }
      activo = true;
      runOnUiThread(() -> {
        estado.setText("Escuchando en el puerto " + puerto);
        botonServidor.setText("Detener");
        botonServidor.setEnabled(true);
      });
      try {
        while (activo) {
          atender(servidor.accept());
        }
      } catch (Exception e) {
        // el servidor se cerró
      }
    }).start();
  }

  private void atender(final Socket s) {
    new Thread(() -> {
      Cliente c = null;
      try {
        BufferedReader entrada = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
        PrintWriter salida = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true);

        String linea = entrada.readLine();
        if (linea == null || !linea.startsWith("HOLA|")) {
          s.close();
          return;
        }

        final Cliente nuevo = new Cliente();
        String nombre = linea.substring(5).trim();
        nuevo.nombre = nombre.isEmpty() ? "Control sin nombre" : nombre;
        nuevo.ip = s.getInetAddress().getHostAddress();
        nuevo.socket = s;
        nuevo.salida = salida;
        c = nuevo;

        runOnUiThread(() -> {
          clientes.add(nuevo);
          adaptador.notifyDataSetChanged();
          estado.setText("Control detectado: " + nuevo.nombre + " (" + nuevo.ip + ")");
        });

        String evento;
        while ((evento = entrada.readLine()) != null) {
          Remoto.procesar(evento);
        }
      } catch (Exception e) {
        // conexión cerrada o fallida
      } finally {
        try {
          s.close();
        } catch (Exception e) {
          // nada
        }
        final Cliente salio = c;
        if (salio != null) {
          runOnUiThread(() -> {
            clientes.remove(salio);
            adaptador.notifyDataSetChanged();
            if (activo) {
              estado.setText("Control desconectado: " + salio.nombre);
            }
          });
        }
      }
    }).start();
  }

  private void detener() {
    activo = false;
    final ServerSocket ss = servidor;
    final ArrayList<Cliente> copia = new ArrayList<>(clientes);
    clientes.clear();
    adaptador.notifyDataSetChanged();
    botonServidor.setText("Iniciar");
    estado.setText("Servidor detenido");

    new Thread(() -> {
      try {
        if (ss != null) {
          ss.close();
        }
      } catch (Exception e) {
        // nada
      }
      for (Cliente c : copia) {
        try {
          c.socket.close();
        } catch (Exception e) {
          // nada
        }
      }
    }).start();
  }

  private String obtenerIps() {
    StringBuilder sb = new StringBuilder();
    try {
      for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
        if (ni.isLoopback() || !ni.isUp()) {
          continue;
        }
        for (InetAddress a : Collections.list(ni.getInetAddresses())) {
          if (a instanceof Inet4Address) {
            sb.append(ni.getName()).append(": ").append(a.getHostAddress()).append("\n");
          }
        }
      }
    } catch (Exception e) {
      // nada
    }
    String r = sb.toString().trim();
    return r.isEmpty() ? "Sin red (conéctate a Wi-Fi)" : r;
  }

  @Override
  protected void onResume() {
    super.onResume();
    botonAccesibilidad.setText(Remoto.servicio != null
        ? "Accesibilidad: ACTIVA ✔"
        : "Activar accesibilidad (necesario)");
  }

  @Override
  public void onBackPressed() {
    moveTaskToBack(true);
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    if (activo) {
      detener();
    }
  }
}
