package test.lp1.probe;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import java.io.IOException;
import java.net.*;

public final class Probe extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        TextView view=new TextView(this);
        setContentView(view);
        new Thread(() -> {
            boolean connected=false;
            try(Socket s=new Socket()) {
                s.connect(new InetSocketAddress("10.0.2.2",18081),2500);
                connected=true;
            } catch(IOException ignored) {}
            String msg=connected?"LP1_TCP_CONNECTED":"LP1_TCP_BLOCKED";
            runOnUiThread(() -> view.setText(msg));
        }).start();
    }
}
