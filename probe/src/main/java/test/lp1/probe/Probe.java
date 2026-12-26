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
        view.setPadding(40,140,40,40);
        view.setTextSize(17);
        setContentView(view);
        Bundle config=getSystemService(android.content.RestrictionsManager.class).getApplicationRestrictions();
        boolean west=config!=null && config.containsKey("lp1.zone");
        if(west) {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(config.getString("lp1.zone")));
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag(config.getString("lp1.locale")));
        }
        String env=west?java.util.TimeZone.getDefault().getID()+" / "+java.util.Locale.getDefault().toLanguageTag()
            +" / "+config.getString("lp1.latitude")+","+config.getString("lp1.longitude"):"SYSTEM_DEFAULT";
        view.setText(env);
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
            String udp="UDP_BLOCKED";
            try(DatagramSocket socket=new DatagramSocket()) {
                socket.setSoTimeout(1500);
                byte[] bytes={45,12,33};
                socket.connect(InetAddress.getByName("10.0.2.2"),18083);
                socket.send(new DatagramPacket(bytes,bytes.length));
                DatagramPacket reply=new DatagramPacket(new byte[3],3);
                socket.receive(reply);
                if(java.util.Arrays.equals(reply.getData(),bytes)) udp="UDP_DIRECT";
            } catch(IOException ignored) {}
            String msg=env+"\n"+verdict+"\n"+udp;
            runOnUiThread(() -> view.setText(msg));
        }).start();
    }
}
