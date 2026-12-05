package com.adarukin.receptor;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public class MainActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    TextView t = new TextView(this);
    t.setText("receptor: funciona");
    t.setTextSize(24);
    setContentView(t);
  }
}
