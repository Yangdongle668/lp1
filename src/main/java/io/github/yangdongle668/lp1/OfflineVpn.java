package io.github.yangdongle668.lp1;

import android.app.*;
import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import java.io.IOException;

/** Sink only. There is deliberately no forwarding socket or fallback route. */
public final class OfflineVpn extends VpnService {
    private ParcelFileDescriptor tunnel;
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if(!Admin.locked(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager n=getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("offline","工作资料离线",NotificationManager.IMPORTANCE_LOW));
        startForeground(42,new Notification.Builder(this,"offline")
            .setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("LP1 · 仅离线")
            .setContentText("工作资料网络已锁定，未连接代理").setOngoing(true).build());
        if(tunnel==null) {
            try {
                tunnel=new Builder().setSession("LP1 Offline")
                    .addAddress("192.0.2.1",32).addRoute("0.0.0.0",0)
                    .addAddress("2001:db8::1",128).addRoute("::",0)
                    .addDnsServer("192.0.2.2").establish();
            } catch(RuntimeException ignored) { /* Lockdown remains mandatory. */ }
        }
        if(tunnel==null) { stopSelf(); return START_NOT_STICKY; }
        return START_STICKY;
    }
    @Override public void onDestroy() {
        if(tunnel!=null) try { tunnel.close(); } catch(IOException ignored) {}
        tunnel=null;
        super.onDestroy();
    }
}
