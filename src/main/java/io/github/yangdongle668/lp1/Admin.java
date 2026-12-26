package io.github.yangdongle668.lp1;

import android.app.admin.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.UserManager;
import android.widget.Toast;
import java.util.*;

public final class Admin extends DeviceAdminReceiver {
    static final String COPY = "io.github.yangdongle668.lp1.COPY";

    static ComponentName name(Context c) { return new ComponentName(c,Admin.class); }
    static boolean work(Context c) {
        return c.getSystemService(UserManager.class).isManagedProfile()
            && c.getSystemService(DevicePolicyManager.class).isProfileOwnerApp(c.getPackageName());
    }
    static boolean locked(Context c) {
        if(!work(c)) return false;
        try {
            DevicePolicyManager m=c.getSystemService(DevicePolicyManager.class);
            Set<String> bypass=m.getAlwaysOnVpnLockdownWhitelist(name(c));
            return c.getPackageName().equals(m.getAlwaysOnVpnPackage(name(c)))
                && m.isAlwaysOnVpnLockdownEnabled(name(c)) && bypass!=null && bypass.isEmpty();
        } catch(RuntimeException e) { return false; }
    }

    // Only our own managed profile. Never change global or parent restrictions.
    static void closeInstallWindow(Context c) {
        if(work(c)) c.getSystemService(DevicePolicyManager.class)
            .addUserRestriction(name(c),UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES);
    }
    static void configure(Context c) throws Exception {
        if(!work(c)) throw new SecurityException("仅限 LP1 工作资料");
        DevicePolicyManager m=c.getSystemService(DevicePolicyManager.class);
        ComponentName owner=name(c);
        m.setProfileEnabled(owner);
        closeInstallWindow(c);
        m.setAlwaysOnVpnPackage(owner,c.getPackageName(),true,Collections.emptySet());
        if(!locked(c)) throw new SecurityException("工作资料未确认网络锁定");
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c,ReceiveActivity.class),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
        IntentFilter filter=new IntentFilter(COPY);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        m.clearCrossProfileIntentFilters(owner);
        m.addCrossProfileIntentFilter(owner,filter,DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT);
    }

    @Override public void onProfileProvisioningComplete(Context c, Intent intent) {
        if(!work(c)) return;
        DevicePolicyManager m=c.getSystemService(DevicePolicyManager.class);
        try { m.setProfileName(name(c),"LP1"); } catch(RuntimeException ignored) {}
        try { configure(c); }
        catch(Exception e) { Toast.makeText(c,"请打开工作区 LP1 完成离线设置",Toast.LENGTH_LONG).show(); }
    }
}
