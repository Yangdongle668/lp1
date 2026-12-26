package io.github.yangdongle668.lp1;

import android.app.*;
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
    private Button local, installed, check;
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

    private Button button(String title, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(title);
        b.setOnClickListener(action);
        b.setAllCaps(false);
        layout.addView(b);
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root = new File(getNoBackupFilesDir(), "archives");
        prefs = getSharedPreferences("archive", MODE_PRIVATE);
        ScrollView page = new ScrollView(this);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24),dp(48),dp(24),dp(40));
        page.addView(layout);
        setContentView(page);
        label("LP1   /   01", 16, 0xff00796b);
        label("单应用空间", 30, 0xff152939);
        label("离线导入测试版 · 0.1", 15, Color.DKGRAY);
        status = label("", 17, 0xff134b51);
        status.setPadding(dp(16),dp(20),dp(16),dp(20));
        status.setBackgroundColor(0xffe5f4f1);
        label("导入成功后会替换上一个副本。只保存安装文件，不复制账号与应用数据。", 15, Color.DKGRAY);
        local = button("从文件导入 APK", v -> startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 1));
        installed = button("从已安装应用复制", v -> choose());
        check = button("校验已保存的副本", v -> task(() -> inspect(true)));
        label("运行功能未开放", 18, 0xff984600);
        label("代理和断网保护尚未接入。本版本不会安装或运行导入的 APK。请保留原应用。", 15, Color.DKGRAY);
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
        if(request==1 && result==RESULT_OK && data!=null && data.getData()!=null) {
            Uri u = data.getData();
            if ("content".equals(u.getScheme())) task(() -> save(u,null));
        }
    }

    private void busy(boolean value) {
        local.setEnabled(!value);
        installed.setEnabled(!value);
        check.setEnabled(!value);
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

    private String save(Uri uri,String pkg) throws Exception {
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
            for(int i=0;i<Math.max(1,paths.size());i++) {
                File file=new File(dir,i+".apk");
                try(InputStream in=uri==null ? new FileInputStream(paths.get(i)) : getContentResolver().openInputStream(uri);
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
            +(verify?"  ·  SHA-256 校验通过":"  ·  已保存");
    }
}
