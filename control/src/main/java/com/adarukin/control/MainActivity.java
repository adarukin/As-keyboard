package com.adarukin.control;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.net.InetSocketAddress;
import java.net.Socket;

public class MainActivity extends Activity {
  private EditText campoIp;
  private EditText campoPuerto;
  private TextView estado;
  private SharedPreferences prefs;

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    setContentView(R.layout.activity_main);

    prefs = getSharedPreferences("control", MODE_PRIVATE);
    campoIp = findViewById(R.id.campoIp);
    campoPuerto = findViewById(R.id.campoPuerto);
    estado = findViewById(R.id.estado);
    Button boton = findViewById(R.id.botonConectar);

    campoIp.setText(prefs.getString("ip", ""));
    campoPuerto.setText(prefs.getString("puerto", "8080"));

    boton.setOnClickListener(v -> conectar());
  }

  private void conectar() {
    final String ip = campoIp.getText().toString().trim();
    final String puertoTxt = campoPuerto.getText().toString().trim();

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

    prefs.edit().putString("ip", ip).putString("puerto", puertoTxt).apply();
    estado.setText("Conectando a " + ip + ":" + puerto + "...");

    new Thread(() -> {
      String resultado;
      try (Socket s = new Socket()) {
        s.connect(new InetSocketAddress(ip, puerto), 3000);
        resultado = "Conectado a " + ip + ":" + puerto;
      } catch (Exception e) {
        resultado = "No se pudo conectar";
      }
      final String r = resultado;
      runOnUiThread(() -> estado.setText(r));
    }).start();
  }
}
