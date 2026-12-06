package com.adarukin.control;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
  private static final int PEDIR_PERMISOS = 10;
  private static final int PEDIR_ENCENDER = 11;
  private static final int PEDIR_VISIBLE = 12;

  private EditText campoNombre;
  private EditText campoIp;
  private EditText campoPuerto;
  private TextView estado;
  private Button botonConectar;
  private Button botonBluetooth;
  private SharedPreferences prefs;
  private volatile Socket socket;
  private boolean bluetoothActivo = false;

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
    botonBluetooth = findViewById(R.id.botonBluetooth);
    Button botonVinculados = findViewById(R.id.botonVinculados);
    Button botonTeclado = findViewById(R.id.botonTeclado);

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
    botonBluetooth.setOnClickListener(v -> alternarBluetooth());
    botonVinculados.setOnClickListener(v -> elegirDispositivo());
    botonTeclado.setOnClickListener(
        v -> startActivity(new Intent(MainActivity.this, TecladoActivity.class)));
  }

  // ---------- Conexión por IP ----------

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
        s.setTcpNoDelay(true);

        PrintWriter salida = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true);
        BufferedReader entrada = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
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
        Conexion.salida = null;
        final String msg = conecto ? "Desconectado" : "No se pudo conectar";
        runOnUiThread(() -> {
          estado.setText(msg);
          botonConectar.setText("Conectar");
          botonConectar.setEnabled(true);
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

  // ---------- Bluetooth ----------

  private void alternarBluetooth() {
    if (bluetoothActivo) {
      Bluetooth.detener();
      bluetoothActivo = false;
      botonBluetooth.setText("Conectar por Bluetooth");
      estado.setText("Bluetooth detenido");
      return;
    }
    if (BluetoothAdapter.getDefaultAdapter() == null) {
      estado.setText("Este teléfono no tiene Bluetooth");
      return;
    }
    pedirPermisosYContinuar();
  }

  private void pedirPermisosYContinuar() {
    if (Build.VERSION.SDK_INT >= 31) {
      boolean falta =
          checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
              || checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED;
      if (falta) {
        requestPermissions(new String[]{
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE}, PEDIR_PERMISOS);
        return;
      }
    }
    encenderYContinuar();
  }

  @Override
  public void onRequestPermissionsResult(int codigo, String[] permisos, int[] resultados) {
    super.onRequestPermissionsResult(codigo, permisos, resultados);
    if (codigo == PEDIR_PERMISOS) {
      boolean todos = resultados.length > 0;
      for (int r : resultados) {
        if (r != PackageManager.PERMISSION_GRANTED) {
          todos = false;
        }
      }
      if (todos) {
        encenderYContinuar();
      } else {
        estado.setText("Falta el permiso de Bluetooth");
      }
    }
  }

  private void encenderYContinuar() {
    BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
    if (!ad.isEnabled()) {
      estado.setText("Encendiendo Bluetooth...");
      startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), PEDIR_ENCENDER);
      return;
    }
    arrancarBluetooth();
  }

  @Override
  protected void onActivityResult(int codigo, int resultado, Intent datos) {
    super.onActivityResult(codigo, resultado, datos);
    if (codigo == PEDIR_ENCENDER) {
      if (resultado == RESULT_OK) {
        new Handler(Looper.getMainLooper()).postDelayed(this::arrancarBluetooth, 800);
      } else {
        estado.setText("El Bluetooth no se encendió");
      }
    } else if (codigo == PEDIR_VISIBLE) {
      if (resultado == RESULT_CANCELED) {
        estado.setText("No se activó la visibilidad. Si el otro dispositivo no ve As-control, toca el botón otra vez.");
      }
    }
  }

  private void arrancarBluetooth() {
    bluetoothActivo = true;
    botonBluetooth.setText("Detener Bluetooth");
    Bluetooth.alEstado = texto -> runOnUiThread(() -> estado.setText(texto));
    Bluetooth.alConectar = () -> runOnUiThread(
        () -> startActivity(new Intent(MainActivity.this, TecladoActivity.class)));
    Bluetooth.iniciar(this);

    Intent visible = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
    visible.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
    startActivityForResult(visible, PEDIR_VISIBLE);
  }

  private void elegirDispositivo() {
    if (!bluetoothActivo) {
      estado.setText("Primero toca \"Conectar por Bluetooth\"");
      return;
    }
    Set<BluetoothDevice> vinculados = BluetoothAdapter.getDefaultAdapter().getBondedDevices();
    if (vinculados == null || vinculados.isEmpty()) {
      estado.setText("Aún no hay dispositivos vinculados. Vincula primero desde el otro dispositivo.");
      return;
    }
    final List<BluetoothDevice> lista = new ArrayList<>(vinculados);
    String[] nombres = new String[lista.size()];
    for (int i = 0; i < nombres.length; i++) {
      String n = lista.get(i).getName();
      nombres[i] = n != null ? n : lista.get(i).getAddress();
    }
    new AlertDialog.Builder(this)
        .setTitle("Conectar a...")
        .setItems(nombres, (d, i) -> Bluetooth.conectarA(lista.get(i)))
        .show();
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    desconectar();
    Bluetooth.detener();
  }
}
