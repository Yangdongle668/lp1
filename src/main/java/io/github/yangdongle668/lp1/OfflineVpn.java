package io.github.yangdongle668.lp1;

import android.app.*;
import android.content.*;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import org.json.*;

/** The profile policy remains in force before, during and after this service. */
public final class OfflineVpn extends VpnService {
    static final String RELOAD="io.github.yangdongle668.lp1.RELOAD";
    static volatile String state="等待系统 VPN 服务";
    static volatile boolean ready;
    static volatile long checked;
    private static final ScheduledExecutorService queue=Executors.newSingleThreadScheduledExecutor();
    private volatile int generation;
    private volatile boolean closed;
    private ParcelFileDescriptor sink;
    private boolean running;
    private int failures;
    private String node;
    private Notification note(String message) {
        return new Notification.Builder(this,"lp1-net")
            .setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("LP1 · 工作资料")
            .setContentText(message).setOngoing(true).build();
    }
    private void publish(String message) {
        if(closed) return;
        state=message;
        getSystemService(NotificationManager.class).notify(42,note(message));
    }
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if(!Admin.locked(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("lp1-net","工作资料网络",NotificationManager.IMPORTANCE_LOW));
        startForeground(42,note(state));
        if(generation==0 || (intent!=null && RELOAD.equals(intent.getAction()))) {
            int token=++generation;
            ready=false;
            queue.execute(()->apply(token));
        }
        return START_STICKY;
    }
    private ParcelFileDescriptor route(String name) throws Exception {
        // Only LP1's own controller and transport may use the underlying network.
        ParcelFileDescriptor fd=new Builder().setSession(name).setMtu(1400)
            .addDisallowedApplication(getPackageName())
            .addAddress("198.18.0.1",30).addRoute("0.0.0.0",0)
            .addAddress("fdfe:dcba:9876::1",126).addRoute("::",0)
            .addDnsServer("198.18.0.2").establish();
        if(fd==null) throw new IllegalStateException();
        return fd;
    }
    private void release() {
        if(running) {
            try { Core.invoke(3,0,new byte[0]); } catch(Exception ignored) {}
            running=false;
        }
        if(sink!=null) try {sink.close();} catch(Exception ignored) {}
        sink=null;
    }
    private boolean valid(int token) { return !closed && generation==token; }
    private void apply(int token) {
        if(!valid(token)) return;
        ready=false;
        failures=0;
        release();
        if(!Admin.locked(this)) { publish("系统锁定失效，请重新设置"); return; }
        try {
            sink=route("LP1 Offline");
            if(!Core.settings(this).getBoolean("enabled",false)) {publish("离线锁定 · 未启用节点");return;}
            JSONObject cfg=Core.load(this);
            JSONObject p=cfg.getJSONArray("nodes").getJSONObject(cfg.getInt("which"));
            node=p.getString("name");
            publish("连接中 · "+node);
            String host=p.getString("server");
            if(!android.net.InetAddresses.isNumericAddress(host)) {
                if(!p.has("sni") && !p.has("servername")) {
                    if(p.getString("type").matches("vmess|vless")) p.put("servername",host);
                    else p.put("sni",host);
                }
                p.put("server",InetAddress.getByName(host).getHostAddress());
            }
            if(!valid(token)) return;
            JSONObject req=new JSONObject().put("Dir",getNoBackupFilesDir().getAbsolutePath()).put("Proxy",p);
            int fd=sink.detachFd();
            sink=null;
            running=true;
            String result=Core.invoke(2,fd,req.toString().getBytes(StandardCharsets.UTF_8));
            if(!"ok".equals(result)) {
                release();
                if(!result.startsWith("tun") && !"internal".equals(result)) try {ParcelFileDescriptor.adoptFd(fd).close();} catch(Exception ignored) {}
                publish("节点未启用 · "+result+" · 保持锁定");
                return;
            }
            publish("隧道已建立 · "+node+" · 正在测速");
            check(token);
        } catch(Exception e) {
            if(!valid(token)) return;
            publish("连接失败 · 保持锁定，15 秒后重试");
            queue.schedule(()->apply(token),15,TimeUnit.SECONDS);
        }
    }
    private void check(int token) {
        if(!valid(token)) return;
        if(!Admin.locked(this)) {
            ready=false;
            release();
            publish("系统锁定失效，请重新设置");
            return;
        }
        String ms="";
        try {ms=Core.invoke(4,0,new byte[0]);} catch(Exception ignored) {}
        if(!valid(token)) return;
        boolean ok=ms.matches("[0-9]+");
        checked=android.os.SystemClock.elapsedRealtime();
        ready=ok;
        failures=ok?0:failures+1;
        publish(ok?"Global · "+node+" · "+ms+" ms":"测速未通过 · "+node+" · 禁止直连");
        queue.schedule(()->{if(failures>=3)apply(token);else check(token);},ok?45:12,TimeUnit.SECONDS);
    }
    @Override public void onDestroy() {
        closed=true;
        generation++;
        ready=false;
        state="VPN 服务已停止";
        queue.execute(this::release);
        super.onDestroy();
    }
}
