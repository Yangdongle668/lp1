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
            String verdict="LP1_TCP_BLOCKED";
            try(Socket s=new Socket()) {
                s.connect(new InetSocketAddress("10.0.2.2",18081),2500);
                s.setSoTimeout(3500);
                s.getOutputStream().write("GET / HTTP/1.0\r\n\r\n".getBytes());
                int ch=s.getInputStream().read();
                if(ch=='H') verdict="LP1_TCP_CONNECTED";
                if(ch=='P') verdict="LP1_VIA_PROXY";
            } catch(IOException ignored) {}
            String msg=verdict;
            runOnUiThread(() -> view.setText(msg));
        }).start();
    }
}
