package com.adarukin.control;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public class MainActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    TextView t = new TextView(this);
    t.setText("control: funciona");
    t.setTextSize(24);
    setContentView(t);
  }
}
