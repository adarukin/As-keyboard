package com.adarukin.control;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import android.content.Intent;

public class MainActivity extends Activity {
  private EditText campoNombre;
  private EditText campoIp;
  private EditText campoPuerto;
  private TextView estado;
  private Button botonConectar;
  private SharedPreferences prefs;
  private volatile Socket socket;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    setContentView(R.layout.activity_main);

    prefs = getSharedPreferences("control", MODE_PRIVATE);
    campoNombre = findViewById(R.id.campoNombre);
    campoIp = findViewById(R.id.campoIp);
    campoPuerto = findViewById(R.id.campoPuerto);
    estado = findViewById(R.id.estado);
    botonConectar = findViewById(R.id.botonConectar);

    campoNombre.setText(prefs.getString("nombre", "Control 1"));
    campoIp.setText(prefs.getString("ip", ""));
    campoPuerto.setText(prefs.getString("puerto", "8080"));

    botonConectar.setOnClickListener(v -> {
      if (socket != null) {
        desconectar();
      } else {
        conectar();
      }
    });
  }

  private void conectar() {
    final String ip = campoIp.getText().toString().trim();
    final String puertoTxt = campoPuerto.getText().toString().trim();

    String nombre = campoNombre.getText().toString().trim().replace("|", "").replace("\n", "");
    if (nombre.isEmpty()) {
      nombre = "Control sin nombre";
    }
    final String nombreFinal = nombre;

    if (!ip.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
      estado.setText("IP no válida");
      return;
    }

    int p;
    try {
      p = Integer.parseInt(puertoTxt);
    } catch (Exception e) {
      estado.setText("Puerto no válido");
      return;
    }
    if (p < 1 || p > 65535) {
      estado.setText("Puerto fuera de rango (1-65535)");
      return;
    }
    final int puerto = p;

    prefs.edit()
        .putString("nombre", nombreFinal)
        .putString("ip", ip)
        .putString("puerto", puertoTxt)
        .apply();
    estado.setText("Conectando a " + ip + ":" + puerto + "...");
    botonConectar.setEnabled(false);

    new Thread(() -> {
      Socket s = new Socket();
      boolean conecto = false;
      try {
        s.connect(new InetSocketAddress(ip, puerto), 3000);
        conecto = true;
        socket = s;

        PrintWriter salida = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true);
        BufferedReader entrada = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
        s.setTcpNoDelay(true);
        Conexion.salida = salida;
        salida.println("HOLA|" + nombreFinal);

        runOnUiThread(() -> {
          estado.setText("Conectado. Esperando que el receptor te acepte...");
          botonConectar.setText("Desconectar");
          botonConectar.setEnabled(true);
        });

        String linea;
        while ((linea = entrada.readLine()) != null) {
          if (linea.equals("ACEPTADO")) {
            runOnUiThread(() -> {
              estado.setText("Conexión exitosa");
              startActivity(new Intent(MainActivity.this, TecladoActivity.class));
            });
          }
        }
      } catch (Exception e) {
        // conexión cerrada o fallida
      } finally {
        try {
          s.close();
        } catch (Exception e) {
          // nada
        }
        socket = null;
        final String msg = conecto ? "Desconectado" : "No se pudo conectar";
        runOnUiThread(() -> {
          estado.setText(msg);
          botonConectar.setText("Conectar");
          botonConectar.setEnabled(true);
        Conexion.salida = null;
        });
      }
    }).start();
  }

  private void desconectar() {
    final Socket s = socket;
    if (s != null) {
      new Thread(() -> {
        try {
          s.close();
        } catch (Exception e) {
          // nada
        }
      }).start();
    }
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    desconectar();
  }
}
