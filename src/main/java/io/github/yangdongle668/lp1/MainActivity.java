package io.github.yangdongle668.lp1;

import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.os.UserManager;
import androidx.core.content.FileProvider;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout layout;
    private TextView status;
    private Button local, installed, check, action, launch;
    private boolean work;
    private TextView net;
    private final android.os.Handler ui=new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean autoPending;
    private long deadline;
    private final Runnable update=new Runnable(){
        public void run() {
            if(net==null || isFinishing()) return;
            net.setText(OfflineVpn.state);
            boolean online=OfflineVpn.ready && android.os.SystemClock.elapsedRealtime()-OfflineVpn.checked<60000;
            net.setTextColor(online?0xff64e8bc:0xffffc37b);
            boolean enabled=Core.settings(MainActivity.this).getBoolean("enabled",false);
            if(launch!=null) launch.setText(enabled?(autoPending?"等待测速 · 点此取消":"连接并启动"):"离线启动");
            if(autoPending) {
                if(!enabled || android.os.SystemClock.elapsedRealtime()>deadline) {
                    autoPending=false;
                    status.setText("没有通过节点验证，已取消自动启动");
                } else if(online && hasWindowFocus()) {
                    autoPending=false;
                    launchTarget();
                }
            }
            ui.postDelayed(this,900);
        }
    };
    private Button profileButton;
    private List<android.os.UserHandle> copies() {
        try {
            return getSystemService(CrossProfileApps.class).getTargetUserProfiles();
        } catch(RuntimeException e) { return Collections.emptyList(); }
    }
    private boolean canCreate() {
        try { return getSystemService(DevicePolicyManager.class).isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE); }
        catch(RuntimeException e) {return false;}
    }
    private void refreshProfile() {
        if(profileButton==null) return;
        profileButton.setText(!copies().isEmpty()?"打开工作区 LP1":canCreate()?"创建工作资料":"查找工作区 LP1");
    }
    private void openProfile() {
        List<android.os.UserHandle> targets=copies();
        if(targets.isEmpty()) {
            if(canCreate()) provision(); else diagnose();
            return;
        }
        if(targets.size()!=1) {diagnose();return;}
        try {
            getSystemService(CrossProfileApps.class).startMainActivity(
                new ComponentName(this,MainActivity.class),targets.get(0));
        } catch(RuntimeException e) {
            prefs.edit().putString("openError",e.getClass().getSimpleName()).apply();
            diagnose();
        }
    }
    @Override protected void onResume() {
        super.onResume();
        refreshProfile();
        ui.removeCallbacks(update);
        if(net!=null) ui.post(update);
    }
    @Override protected void onPause() {
        ui.removeCallbacks(update);
        super.onPause();
    }
    private File root;
    private SharedPreferences prefs;
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView label(String text, int size, int color) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextColor(color);
        v.setTextSize(size);
        v.setPadding(0,dp(10),0,dp(10));
        layout.addView(v);
        return v;
    }

    private android.graphics.drawable.GradientDrawable tile(int color,int radius) {
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
    private void section(String title) {
        TextView t=label(title,13,0xff9caec9);
        t.setPadding(dp(3),dp(18),0,dp(4));
        t.setLetterSpacing(0.06f);
    }
    private Button primary(String title, View.OnClickListener listener) {
        Button b=button(title,listener);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),tile(0xff64e8bc,16),null));
        b.setTextColor(0xff082620);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(56));
        return b;
    }
    private Button button(String title, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(title);
        b.setOnClickListener(action);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3342e0b0),tile(0xff1a263b,14),null));
        b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        b.setTextColor(0xffeef4fe);
        b.setTextSize(15);
        b.setPadding(dp(16),dp(11),dp(16),dp(11));
        b.setMinHeight(dp(48));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=dp(7);
        layout.addView(b,params);
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root = new File(getFilesDir(), "archives");
        File legacy = new File(getNoBackupFilesDir(), "archives");
        if(legacy.exists() && !root.exists()) legacy.renameTo(root);
        work = Admin.work(this);
        prefs = getSharedPreferences("archive", MODE_PRIVATE);
        ScrollView page = new ScrollView(this);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        page.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
            return insets;
        });
        layout.setPadding(dp(20),dp(16),dp(20),dp(26));
        page.addView(layout);
        setContentView(page);
        TextView brand=label(work?"LP1     /     工作区":"LP1     /     个人区",14,0xff64e8bc);
        brand.setCompoundDrawablesWithIntrinsicBounds(R.drawable.lp1,0,0,0);
        brand.setCompoundDrawablePadding(dp(12));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        TextView heading=label(work?"我的工作空间":"设置独立空间",27,0xfff2f6ff);
        heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        if(work) {
            net=label(OfflineVpn.state,15,0xff64e8bc);
            net.setBackground(tile(0xff132f34,16));
            net.setPadding(dp(16),dp(16),dp(16),dp(16));
            launch=primary("离线启动",v -> {
                if(Core.settings(this).getBoolean("enabled",false)) {
                    if(autoPending) autoPending=false;
                    else connectAndLaunch();
                } else launchTarget();
            });
            section("网络与环境");
            button("节点与订阅",v->networkMenu());
            button("检查并启用离线锁定",v -> {
                try { Admin.configure(this); status.setText("系统已确认 VPN 锁定，未配置例外"); }
                catch(Exception e) { status.setText("设置失败 · "+e.getMessage()); }
            });
            button("运行环境与自动启动",v->environment());
            section("应用管理");
        } else {
            label("首次使用请创建专用工作资料。设置完成后，可以直接从这里进入工作区。",14,0xffb7c8dd);
            profileButton=primary("创建工作资料",v->openProfile());
            button("检查配置与故障诊断",v->diagnose());
            section("01   选择一个应用");
        }
        status=label("",14,0xffcce3ff);
        status.setPadding(dp(15),dp(14),dp(15),dp(14));
        status.setBackground(tile(0xff132038,14));
        local=button("从文件导入 APK",v->startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),1));
        installed=button("从已安装应用复制",v->choose());
        check=button("校验已保存的副本",v->task(()->inspect(true)));
        if(work) {
            installed.setVisibility(View.GONE);
            action=button("安装到工作资料",v->confirmInstall());
            if(getClass()==MainActivity.class && state==null && prefs.contains("target")
                && Core.settings(this).getBoolean("auto",false) && Core.settings(this).getBoolean("enabled",false)) connectAndLaunch();
        } else {
            section("02   在工作区确认接收");
            action=button("传送到工作区",v->transfer());
        }
        label("新导入会替换旧副本。账号和应用数据不会复制。",13,0xff9caec9);
        label("LP1    ·    0.12",12,0xff8496af);
        task(() -> inspect(false));
    }

    private void choose() {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        TreeMap<String,String> apps = new TreeMap<>();
        PackageManager pm = getPackageManager();
        for (ResolveInfo r: pm.queryIntentActivities(launcher,0)) {
            ApplicationInfo a = r.activityInfo.applicationInfo;
            if (!getPackageName().equals(a.packageName))
                apps.put(a.loadLabel(pm)+"\n"+a.packageName,a.packageName);
        }
        String[] names = apps.keySet().toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("选择要复制的应用")
            .setItems(names,(dialog,i) -> task(() -> save(null,apps.get(names[i]))))
            .setNegativeButton("取消",null).show();
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==72) {
            prefs.edit().putString("setup",result==RESULT_OK?"系统已受理":"取消或失败 ("+result+")").apply();
            if(result!=RESULT_OK) diagnose();
            else status.setText("系统已受理。请等待工作资料就绪后传送应用。");
            return;
        }
        if(request==8 && result==RESULT_OK && data!=null && data.getData()!=null && work) {
            Uri uri=data.getData();
            task(()->present(Core.read(getContentResolver().openInputStream(uri)),""));
        }
        if(request==1 && result==RESULT_OK && data!=null && data.getData()!=null) {
            Uri u = data.getData();
            if ("content".equals(u.getScheme())) task(() -> save(Collections.singletonList(u),null));
        }
    }

    private void busy(boolean value) {
        local.setEnabled(!value);
        installed.setEnabled(!value);
        check.setEnabled(!value);
        action.setEnabled(!value);
        if(launch!=null) launch.setEnabled(!value);
    }

    private void task(Callable<String> job) {
        busy(true);
        status.setText("正在读取，请稍候…");
        worker.execute(() -> {
            String result;
            try { result = job.call(); }
            catch(Exception e) { result = "操作失败 · " + e.getMessage(); }
            String message = result;
            runOnUiThread(() -> {
                if(isDestroyed() || isFinishing()) return;
                status.setText(message);
                busy(false);
            });
        });
    }

    private static String digest(InputStream in,OutputStream out) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] buf = new byte[65536];
        int n;
        while((n=in.read(buf))!=-1) {
            sha.update(buf,0,n);
            if(out!=null) out.write(buf,0,n);
        }
        return android.util.Base64.encodeToString(sha.digest(),android.util.Base64.NO_WRAP);
    }

    private void clean(String keep) {
        File[] dirs = root.listFiles();
        if(dirs==null) return;
        for(File d:dirs) if(!d.getName().equals(keep)) {
            File[] files=d.listFiles();
            if(files!=null) for(File p:files) p.delete();
            d.delete();
        }
    }

    private String save(List<Uri> uris,String pkg) throws Exception {
        String id=UUID.randomUUID().toString();
        File dir=new File(root,id);
        if(!dir.mkdirs()) throw new IOException("无法创建存储目录");
        try {
            PackageManager pm=getPackageManager();
            List<String> paths=new ArrayList<>();
            if(pkg!=null) {
                ApplicationInfo a=pm.getApplicationInfo(pkg,0);
                paths.add(a.sourceDir);
                if(a.splitSourceDirs!=null) Collections.addAll(paths,a.splitSourceDirs);
            }
            JSONArray hashes=new JSONArray();
            long bytes=0;
            for(int i=0;i<(uris==null?paths.size():uris.size());i++) {
                File file=new File(dir,i+".apk");
                try(InputStream in=uris==null ? new FileInputStream(paths.get(i)) : getContentResolver().openInputStream(uris.get(i));
                    FileOutputStream out=new FileOutputStream(file)) {
                    if(in==null) throw new IOException("请重新选择文件");
                    hashes.put(digest(in,out));
                    out.getFD().sync();
                }
                bytes+=file.length();
            }
            PackageInfo info=pm.getPackageArchiveInfo(new File(dir,"0.apk").getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
            if(info==null || info.signingInfo==null || (pkg!=null && !pkg.equals(info.packageName)))
                throw new IOException("无法解析已签名的基础 APK");
            if(getPackageName().equals(info.packageName)) throw new IOException("不能导入 LP1 自身");
            JSONObject record=new JSONObject().put("id",id).put("package",info.packageName)
                .put("version",info.getLongVersionCode()).put("bytes",bytes).put("hashes",hashes);
            if(!prefs.edit().putString("current",record.toString()).commit()) throw new IOException("保存失败");
        } finally {
            clean(new JSONObject(prefs.getString("current","{}")).optString("id"));
        }
        return inspect(true);
    }

    private String inspect(boolean verify) throws Exception {
        JSONObject record=new JSONObject(prefs.getString("current","{}"));
        String id=record.optString("id");
        clean(id);
        if(id.isEmpty()) return "还没有导入应用";
        JSONArray hashes=record.getJSONArray("hashes");
        for(int i=0;i<hashes.length();i++) {
            File file=new File(new File(root,id),i+".apk");
            if(!file.isFile()) throw new IOException("文件缺失，请重新导入");
            if(verify) try(InputStream in=new FileInputStream(file)) {
                if(!hashes.getString(i).equals(digest(in,null))) throw new IOException("校验失败，请重新导入");
            }
        }
        return record.getString("package")+"\n版本号 "+record.getLong("version")+"  ·  "+hashes.length()+" 个文件\n"
            +android.text.format.Formatter.formatFileSize(this,record.getLong("bytes"))
            +(verify?"  ·  SHA-256 校验通过":"  ·  已保存")+(work?"\n"+prefs.getString("result",""):"");
    }

    void receive(List<Uri> parts) {
        task(() -> save(parts,null));
    }

    private JSONObject current() throws Exception {
        String json=prefs.getString("current",null);
        if(json==null) throw new IOException("请先导入应用");
        return new JSONObject(json);
    }

    private void diagnose() {
        DevicePolicyManager m=getSystemService(DevicePolicyManager.class);
        String mode=DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE;
        boolean feature=getPackageManager().hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS);
        boolean allowed=m.isProvisioningAllowed(mode);
        int count=getSystemService(UserManager.class).getUserProfiles().size();
        int peers=copies().size();
        String advice=peers==1?"系统发现另一份 LP1。点击首页「打开工作区 LP1」，进入后确认页首标有「工作区」。":
            peers>1?"发现多份 LP1，未自动选择。请从系统工作资料中打开。":!feature?"此系统没有声明工作资料支持。":
            !allowed?"系统不允许创建，也未发现可打开的 LP1。请在系统设置搜索「工作资料」，确认已开启。资料数量不能确认管理员归属，请勿删除现有资料。":
            "系统允许发起设置。若向导报错，先检查是否出现带公文包的 LP1。若有，请直接打开它并检查锁定。";
        String report="LP1 0.12 · Android "+android.os.Build.VERSION.RELEASE+" · "+android.os.Build.MODEL+
            "\n工作资料支持  "+(feature?"是":"否")+"\n系统允许创建  "+(allowed?"是":"否")+
            "\n可见用户资料数（含本人）  "+count+"\n可跨资料打开的 LP1  "+peers+"\n最近启动异常  "+prefs.getString("openError","无")+"\n上次向导  "+prefs.getString("setup","尚未启动");
        new AlertDialog.Builder(this).setTitle("配置诊断").setMessage(report+"\n\n"+advice)
            .setNegativeButton("关闭",null).setPositiveButton("复制诊断",(x,y)->
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("LP1",report))).show();
    }
    private void provision() {
        String mode=DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE;
        DevicePolicyManager m=getSystemService(DevicePolicyManager.class);
        if(!m.isProvisioningAllowed(mode)) {
            status.setText("系统不允许创建工作资料。若已有 LP1 工作资料，请直接传送。请勿删除已有企业资料。");
            return;
        }
        new AlertDialog.Builder(this).setTitle("创建专用工作资料？")
            .setMessage("LP1 将管理新工作资料、安装你确认的应用并强制该资料离线。系统会显示公文包标记。移除工作资料会删除其中的全部数据。")
            .setNegativeButton("取消",null).setPositiveButton("进入系统设置",(a,b)->{
                try {
                    prefs.edit().putString("setup","已发起").apply();
                    Intent setup=new Intent(mode).putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,Admin.name(this));
                    // Allow the platform to provision locally if the role holder updater is unavailable.
                    setup.putExtra("android.app.extra.PROVISIONING_ALLOW_OFFLINE",true);
                    startActivityForResult(setup,72);
                } catch(RuntimeException e) { status.setText("无法打开系统工作资料设置 · "+e.getMessage()); }
            }).show();
    }

    private File part(JSONObject r,int i) throws Exception {
        return new File(new File(root,r.getString("id")),i+".apk");
    }

    private void transfer() {
        try {
            JSONObject r=current();
            Intent send=new Intent(Admin.COPY).addCategory(Intent.CATEGORY_DEFAULT)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ClipData data=null;
            for(int i=0;i<r.getJSONArray("hashes").length();i++) {
                Uri u=FileProvider.getUriForFile(this,getPackageName()+".transfer",part(r,i));
                if(data==null) data=ClipData.newRawUri("LP1",u);
                else data.addItem(new ClipData.Item(u));
            }
            send.setClipData(data);
            ResolveInfo handler=getPackageManager().resolveActivity(send,PackageManager.MATCH_DEFAULT_ONLY);
            if(handler==null || !"android".equals(handler.activityInfo.packageName)
                || !(handler.activityInfo.name.contains("ForwardIntent") || handler.activityInfo.name.endsWith("IntentForwarderActivity")))
                throw new IOException("未找到系统工作区转发器 ("+(handler==null?"none":handler.activityInfo.name)+")。请打开工作区 LP1 启用离线锁定，或在工作区直接选择 APK。");
            startActivity(send);
        } catch(Exception e) { status.setText("传送失败 · "+e.getMessage()); }
    }

    private void requireLock() {
        if(!Admin.locked(this)) throw new SecurityException("未确认离线锁定，请先检查工作资料策略");
    }

    private void confirmInstall() {
        try {
            requireLock();
            JSONObject r=current();
            String pkg=r.getString("package");
            String old=prefs.getString("target",pkg);
            if(!old.equals(pkg) && getPackageManager().getLaunchIntentForPackage(old)!=null)
                throw new IOException("已有目标 "+old+"，请先在工作资料中手动卸载旧目标");
            new AlertDialog.Builder(this).setTitle("确认工作区安装")
                .setMessage(pkg+"\n版本号 "+r.getLong("version")+"\nLP1 将在专用工作资料内临时允许申请安装外部 APK。仅为 LP1 授权，完成后恢复限制。仅安装可信应用。同包名升级可能同步更新个人区的程序版本。两边应用数据独立。")
                .setNegativeButton("取消",null)
                .setPositiveButton("安装",(a,b) -> task(() -> install(r))).show();
        } catch(Exception e) { status.setText(e.getMessage()); }
    }

    private String install(JSONObject r) throws Exception {
        requireLock();
        PackageInstaller installer=getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        String pkg=r.getString("package");
        params.setAppPackageName(pkg);
        params.setSize(r.getLong("bytes"));
        int id=installer.createSession(params);
        try(PackageInstaller.Session session=installer.openSession(id)) {
            JSONArray hashes=r.getJSONArray("hashes");
            for(int i=0;i<hashes.length();i++) {
                File file=part(r,i);
                try(InputStream in=new FileInputStream(file);
                    OutputStream out=session.openWrite(i==0?"base.apk":"split"+i+".apk",0,file.length())) {
                    if(!hashes.getString(i).equals(digest(in,out))) throw new IOException("安装文件完整性校验失败");
                    session.fsync(out);
                }
            }
            requireLock();
            Intent result=new Intent(this,InstallResult.class).putExtra("expected",pkg);
            PendingIntent callback=PendingIntent.getBroadcast(this,id,result,PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            prefs.edit().remove("result").apply();
            getSystemService(DevicePolicyManager.class).clearUserRestriction(
                Admin.name(this),UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES);
            Context profileContext=getApplicationContext();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if(Admin.work(profileContext)) Admin.closeInstallWindow(profileContext);
            },120000);
            session.commit(callback.getIntentSender());
        } catch(Exception e) {
            Admin.closeInstallWindow(this);
            installer.abandonSession(id);
            throw e;
        }
        return "已提交安装 · "+pkg+"\n"+prefs.getString("result","请等待系统安装结果，再离线启动");
    }

    private void launchTarget() {
        try {
            requireLock();
            String pkg=prefs.getString("target",null);
            if(pkg==null) throw new IOException(prefs.getString("result","尚未完成安装"));
            Intent intent=getPackageManager().getLaunchIntentForPackage(pkg);
            if(intent==null) throw new IOException("工作资料内找不到可启动的 "+pkg);
            startActivity(intent);
        } catch(Exception e) { status.setText(e.getMessage()); }
    }

    private void connectAndLaunch() {
        if(!Admin.locked(this)) {status.setText("请先启用系统锁定");return;}
        autoPending=true;
        deadline=android.os.SystemClock.elapsedRealtime()+30000;
        if(!OfflineVpn.ready) reload(true);
    }
    private void reload(boolean on) {
        if(!Admin.locked(this)) {status.setText("工作资料未锁定");autoPending=false;return;}
        OfflineVpn.ready=false;
        if(!on) autoPending=false;
        Core.settings(this).edit().putBoolean("enabled",on).apply();
        try {
            startForegroundService(new Intent(this,OfflineVpn.class).setAction(OfflineVpn.RELOAD));
        } catch(RuntimeException e) {
            status.setText("服务启动失败，请检查工作区 VPN 设置");
        }
    }
    private void networkMenu() {
        autoPending=false;
        String[] options={"选择已保存节点","导入 Clash 配置文件","输入 HTTPS 订阅","粘贴节点或 YAML",
            "更新当前订阅","重新连接","断开并保持离线","删除节点和订阅"};
        new AlertDialog.Builder(this).setTitle("Global · 只使用选中节点").setItems(options,(x,i)->{
            switch(i) {
            case 0: task(()->{
                JSONObject data=Core.load(this);
                if(!data.has("nodes")) throw new IOException("请先导入订阅");
                runOnUiThread(()->pick(data));
                return "选择一个节点";
            });break;
            case 1: startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),8);break;
            case 2: case 3: entry(i==2);break;
            case 4: task(()->{
                String url=Core.load(this).optString("url");
                if(url.isEmpty()) throw new IOException("当前没有 HTTPS 订阅");
                return present(Core.fetch(url),url);
            });break;
            case 5: reload(true);break;
            case 6: reload(false);break;
            case 7:
                new AlertDialog.Builder(this).setMessage("删除本工作区保存的节点和订阅地址？")
                    .setPositiveButton("删除",(a,b)->{
                        Core.settings(this).edit().clear().apply();
                        reload(false);
                    }).setNegativeButton("取消",null).show();
            }
        }).setNegativeButton("返回",null).show();
    }
    private void entry(boolean url) {
        EditText editor=new EditText(this);
        editor.setHint(url?"https://…":"proxies: …");
        editor.setMaxLines(6);
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
            (url?android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD:android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        editor.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(url?"订阅地址":"粘贴节点或 YAML")
            .setMessage(url?"LP1 将直接通过 HTTPS 下载订阅，地址仅保存在工作区。":"仅导入节点，忽略规则、策略组、监听端口及外部控制。")
            .setView(editor).setPositiveButton("读取",(x,y)->{
                String value=editor.getText().toString().trim();
                task(()->present(url?Core.fetch(value):value.getBytes(java.nio.charset.StandardCharsets.UTF_8),url?value:""));
            }).setNegativeButton("取消",null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        editor.requestFocus();
    }
    private String present(byte[] bytes,String url) throws Exception {
        JSONArray nodes=Core.parse(bytes);
        JSONObject data=new JSONObject().put("url",url).put("nodes",nodes);
        runOnUiThread(()->pick(data));
        return "已读取 "+nodes.length()+" 个节点，选择后生效";
    }
    private void pick(JSONObject data) {
        if(isFinishing() || isDestroyed()) return;
        JSONArray nodes=data.optJSONArray("nodes");
        if(nodes==null || nodes.length()==0) return;
        String[] names=new String[nodes.length()];
        for(int i=0;i<names.length;i++) {
            JSONObject n=nodes.optJSONObject(i);
            names[i]=n.optString("name")+"  ·  "+n.optString("type");
        }
        new AlertDialog.Builder(this).setTitle("选择节点 · Global")
            .setItems(names,(a,i)->task(()->{
                requireLock();
                Core.save(this,data.put("which",i));
                runOnUiThread(()->reload(true));
                return "已选择 "+names[i];
            })).setNegativeButton("取消",null).show();
    }
    private void environment() {
        String target=prefs.getString("target","");
        String zone=java.util.TimeZone.getDefault().getID();
        String west=java.time.ZonedDateTime.now(java.time.ZoneId.of("America/Los_Angeles"))
            .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm z",Locale.US));
        CheckBox auto=new CheckBox(this);
        auto.setText("打开工作区 LP1 时，节点验证通过后自动启动");
        auto.setChecked(Core.settings(this).getBoolean("auto",false));
        auto.setOnCheckedChangeListener((b,v)->Core.settings(this).edit().putBoolean("auto",v).apply());
        LinearLayout controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.addView(auto);
        TextView support=new TextView(this);
        support.setPadding(dp(20),dp(8),dp(20),dp(8));
        controls.addView(support);
        try {
            ApplicationInfo info=getPackageManager().getApplicationInfo(target,PackageManager.GET_META_DATA);
            if(info.metaData!=null && info.metaData.getBoolean("lp1.environment.v1")) {
                DevicePolicyManager policy=getSystemService(DevicePolicyManager.class);
                Bundle current=policy.getApplicationRestrictions(Admin.name(this),target);
                CheckBox westMode=new CheckBox(this);
                westMode.setText("美西测试环境");
                westMode.setChecked(current!=null && current.containsKey("lp1.zone"));
                support.setText("应用已声明支持。冷启动后读取美西时区、美国英语和洛杉矶测试坐标。系统 GPS 保持原样。");
                controls.addView(westMode);
                westMode.setOnCheckedChangeListener((b,on)->{
                    try {
                        Bundle conf=policy.getApplicationRestrictions(Admin.name(this),target);
                        Bundle next=conf==null?new Bundle():new Bundle(conf);
                        String[] keys={"lp1.zone","lp1.locale","lp1.latitude","lp1.longitude"};
                        String[] values={"America/Los_Angeles","en-US","34.0522","-118.2437"};
                        for(int j=0;j<keys.length;j++) {
                            if(on) next.putString(keys[j],values[j]);
                            else next.remove(keys[j]);
                        }
                        policy.setApplicationRestrictions(Admin.name(this),target,next);
                        support.setText("配置已写入工作资料。请完全关闭目标应用再打开。");
                    } catch(RuntimeException error) {
                        b.setOnCheckedChangeListener(null);
                        westMode.setChecked(!on);
                        b.setEnabled(false);
                        support.setText("写入失败，请检查工作资料管理权限。");
                    }
                });
            } else support.setText("此应用未声明支持 LP1 环境配置，使用系统时区与定位。");
        } catch(Exception e) { support.setText("安装支持的目标应用后可设置测试环境。"); }
        new AlertDialog.Builder(this).setTitle("运行环境").setView(controls)
            .setMessage("设备  "+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+
                "\n系统  Android "+android.os.Build.VERSION.RELEASE+"\n系统时区  "+zone+
                "\n美西时间（参考）  "+west+"\n工作区语言  "+Locale.getDefault().toLanguageTag()+
                "\n定位  使用系统权限，未模拟\n目标  "+target+
                "\nVPN 锁定  "+(Admin.locked(this)?"已确认":"未确认")+
                "\n系统设置只对支持应用语言的目标提供语言选项。")
            .setPositiveButton("完成",null).setNeutralButton("应用语言",(x,y)->{
                try {startActivity(new Intent("android.settings.APP_LOCALE_SETTINGS",Uri.parse("package:"+target)));}
                catch(Exception e){status.setText("系统或目标应用未提供语言设置");}
            }).show();
    }
}
