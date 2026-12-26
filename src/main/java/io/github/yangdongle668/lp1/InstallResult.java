package io.github.yangdongle668.lp1;

import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public final class InstallResult extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        if(!Admin.work(c)) return;
        int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        String pkg=i.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME);
        SharedPreferences p=c.getSharedPreferences("archive",Context.MODE_PRIVATE);
        if(status!=PackageInstaller.STATUS_PENDING_USER_ACTION) Admin.closeInstallWindow(c);
        String msg;
        if(status==PackageInstaller.STATUS_SUCCESS && pkg!=null && pkg.equals(i.getStringExtra("expected"))) {
            msg="工作资料已安装 "+pkg+"，请返回 LP1 离线启动";
            p.edit().putString("target",pkg).apply();
        } else if(status==PackageInstaller.STATUS_PENDING_USER_ACTION) {
            msg="系统要求手动确认，请返回工作区 LP1 重试安装";
            Intent confirm=i.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm!=null && Admin.locked(c)) {
                try { c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                catch(RuntimeException ignored) {}
            }
        } else {
            msg="安装失败 · "+i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        }
        p.edit().putString("result",msg).apply();
        Toast.makeText(c,msg,Toast.LENGTH_LONG).show();
    }
}
