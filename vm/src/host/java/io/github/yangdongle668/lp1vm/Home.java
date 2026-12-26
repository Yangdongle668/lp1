package io.github.yangdongle668.lp1vm;
import android.os.*;
import android.content.*;
import android.app.*;
import android.widget.*;
import java.io.*;

public final class Home extends Panel {
    private static final String PERM="com.termux.permission.RUN_COMMAND";
    TextView report;
    String script;
    private boolean installed(String p){
        try {getPackageManager().getApplicationInfo(p,0);return true;}catch(Exception e){return false;}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        label("本地虚拟机",29,0xffffffff);
        note("离线实验版   /   2 核   ·   2 GB   ·   16 GB 动态盘");
        report=label("",15,0xff90e9de);
        try(BufferedReader in=new BufferedReader(new InputStreamReader(getAssets().open("boot.sh")))){
            StringBuilder b=new StringBuilder();String line;
            while((line=in.readLine())!=null)b.append(line).append("\n");
            script=b.toString();
        }catch(IOException e){note("启动脚本读取失败");return;}
        button("启动独立系统",true,v->launch());
        button("复制手动启动命令",false,v->{
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("LP1 VM","bash <<'LP1VM_END'\n"+script+"LP1VM_END\n"));
            report.setText("请在普通 Termux 会话中粘贴运行，无需 Root");
        });
        label("首次配置",20,0xfffafaff);
        note("1   安装 Termux 和 Termux:X11，在普通 Termux 会话中执行以下命令。");
        TextView commands=label("pkg install x11-repo && pkg install termux-x11-nightly qemu-system-x86-64\nmkdir -p ~/lp1vm/inbox",14,0xffafa7ff);
        commands.setTextIsSelectable(true);
        note("2   自备可信的 Android x86_64 可启动 ISO，放入 Termux 的 ~/lp1vm/android.iso。将 Guest 工具和兼容的 APK 放入 ~/lp1vm/inbox。");
        note("3   首次启动在虚拟机内安装到 16 GB 虚拟盘。以后从该盘启动。不要重复安装。");
        note("未配置网卡，不连接手机 GPS、基站或 Wi-Fi。可在客体中测试 GPS，尚未接入代理上网。跨架构软件模拟可能较慢。");
    }
    @Override public void onResume(){
        super.onResume();
        ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(mem);
        report.setText("Termux  "+(installed("com.termux")?"已安装":"未找到")+"    ·    X11  "+(installed("com.termux.x11")?"已安装":"未找到")+"\n可用内存  "+(mem.availMem>>20)+" MB    ·    无虚拟网卡");
    }
    private void launch(){
        if(!installed("com.termux")||!installed("com.termux.x11")){report.setText("请先完成下方首次配置");return;}
        if(checkSelfPermission(PERM)!=0){
            new AlertDialog.Builder(this).setTitle("允许向 Termux 发送启动命令？")
                .setMessage("直接启动需要 Termux 的外部命令权限和 allow-external-apps 设置。若不希望开放权限，请选手动复制。")
                .setNegativeButton("取消",null).setPositiveButton("申请权限",(a,b)->requestPermissions(new String[]{PERM},7)).show();
            return;
        }
        Intent i=new Intent("com.termux.RUN_COMMAND").setClassName("com.termux","com.termux.app.RunCommandService");
        i.putExtra("com.termux.RUN_COMMAND_PATH","/data/data/com.termux/files/usr/bin/bash");
        i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS",new String[]{"-c",script});
        i.putExtra("com.termux.RUN_COMMAND_BACKGROUND",false);
        try {startService(i);report.setText("已提交请求，请在 Termux 查看启动结果");}
        catch(RuntimeException e){report.setText("无法直接启动，请使用手动命令");}
    }
}