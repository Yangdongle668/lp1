package io.github.yangdongle668.lp1vm;
import android.app.*;
import android.os.*;
import android.location.*;
import android.content.*;
import android.widget.Toast;
public final class Gps extends Service {
    static volatile boolean active;
    private LocationManager gps;
    private boolean added;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private void tick(){
        try {
            Location l=new Location("gps");
            l.setLatitude(34.0522);l.setLongitude(-118.2437);
            l.setAccuracy(10);l.setTime(System.currentTimeMillis());
            l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
            gps.setTestProviderLocation("gps",l);
            active=true;
            timer.postDelayed(this::tick,3000);
        } catch(RuntimeException e){stopSelf();}
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(!Home.supported()){stopSelf();return START_NOT_STICKY;}
        if(added)return START_NOT_STICKY;
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("gps","测试定位",NotificationManager.IMPORTANCE_LOW));
            PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE);
            startForeground(6,new Notification.Builder(this,"gps").setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("LP1 Guest · 洛杉矶模拟定位").setContentText("点此返回停止测试").setContentIntent(open).build());
            gps=getSystemService(LocationManager.class);
            gps.addTestProvider("gps",false,true,false,false,true,true,true,Criteria.POWER_LOW,Criteria.ACCURACY_FINE);
            added=true;
            gps.setTestProviderEnabled("gps",true);
            tick();
        } catch(RuntimeException e){Toast.makeText(this,"请先选择模拟位置信息应用并打开定位",Toast.LENGTH_LONG).show();stopSelf();}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){
        timer.removeCallbacksAndMessages(null);
        if(added)try{gps.removeTestProvider("gps");}catch(RuntimeException ignored){}
        active=false;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}