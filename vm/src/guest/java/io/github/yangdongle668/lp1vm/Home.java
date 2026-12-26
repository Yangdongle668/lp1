package io.github.yangdongle668.lp1vm;
import android.os.*;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.location.*;
import android.widget.*;
import java.util.*;
public final class Home extends Panel {
    TextView result;
    static boolean supported(){return Arrays.asList(Build.SUPPORTED_ABIS).contains("x86_64");}
    final Handler timer=new Handler(Looper.getMainLooper());
    void update(){
        String zone=java.time.ZoneId.systemDefault().getId();
        String fix="等待 GPS";
        try {
            Location l=getSystemService(LocationManager.class).getLastKnownLocation("gps");
            if(l!=null)fix=String.format(Locale.US,"%.4f, %.4f",l.getLatitude(),l.getLongitude())+
                (l.isFromMockProvider()?" · 模拟":" · 最近定位");
        }catch(SecurityException ignored){}
        result.setText(zone+"\n"+fix+"\n"+(Gps.active?"GPS 测试运行中":"GPS 测试已停止"));
        timer.postDelayed(this::update,1500);
    }
    @Override public void onResume(){super.onResume();update();}
    @Override public void onPause(){timer.removeCallbacksAndMessages(null);super.onPause();}
    void settings(String action){
        try{startActivity(new Intent(action));}catch(Exception e){Toast.makeText(this,"请从系统设置手动进入",Toast.LENGTH_SHORT).show();}
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        label("虚拟系统  /  Guest",26,0xffffffff);
        result=label("",16,0xff92efe5);
        if(!supported()){note("仅用于独立 x86_64 测试系统。此设备未开启模拟功能。");return;}
        note("仅在虚拟机内使用。关闭自动时区，选择洛杉矶。在开发者选项中选择 LP1 Guest 为模拟位置信息应用。测试会影响客体内的 GPS 使用者。");
        button("日期与时区",false,v->settings("android.settings.DATE_SETTINGS"));
        button("开发者选项",false,v->settings("android.settings.APPLICATION_DEVELOPMENT_SETTINGS"));
        button("开始洛杉矶 GPS 测试",true,v->{
            if(checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0){
                requestPermissions(new String[]{"android.permission.ACCESS_COARSE_LOCATION","android.permission.ACCESS_FINE_LOCATION"},6);return;
            }
            startForegroundService(new Intent(this,Gps.class));
        });
        button("停止 GPS 测试",false,v->stopService(new Intent(this,Gps.class)));
        button("选择目标应用",false,v->{
            TreeMap<String,String> choices=new TreeMap<>();
            PackageManager pm=getPackageManager();
            for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                String pkg=r.activityInfo.packageName;
                if(!pkg.equals(getPackageName()))choices.put(r.loadLabel(pm)+"\n"+pkg,pkg);
            }
            String[] labels=choices.keySet().toArray(new String[0]);
            new AlertDialog.Builder(this).setItems(labels,(a,n)->getPreferences(0).edit().putString("target",choices.get(labels[n])).apply()).show();
        });
        button("打开目标应用",true,v->{
            Intent i=getPackageManager().getLaunchIntentForPackage(getPreferences(0).getString("target",""));
            if(i!=null)startActivity(i);else Toast.makeText(this,"请先安装并选择目标应用",Toast.LENGTH_SHORT).show();
        });
    }
}