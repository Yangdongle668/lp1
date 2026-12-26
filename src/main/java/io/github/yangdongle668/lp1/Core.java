package io.github.yangdongle668.lp1;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Core {
    static final int MAX=4*1024*1024;
    private static native byte[] call(int op,int fd,byte[] payload);
    static String invoke(int op,int fd,byte[] payload) throws IOException {
        try {
            System.loadLibrary("lp1");
            byte[] result=call(op,fd,payload);
            if(result==null) throw new IOException("内核未响应");
            return new String(result,StandardCharsets.UTF_8);
        } catch(LinkageError e) { throw new IOException("本设备无法加载 Mihomo 内核"); }
    }

    private static synchronized SecretKey key() throws Exception {
        String name="lp1.nodes.v1";
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(store.containsAlias(name)) return (SecretKey)store.getKey(name,null);
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(name,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static SharedPreferences settings(Context c) {
        return c.getSharedPreferences("routing",Context.MODE_PRIVATE);
    }
    static void save(Context c,JSONObject data) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        byte[] encrypted=cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));
        if(!settings(c).edit().putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP))
            .putString("data",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())
            throw new IOException("写入失败");
    }
    static JSONObject load(Context c) throws Exception {
        SharedPreferences p=settings(c);
        if(!p.contains("data")) return new JSONObject();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));
        return new JSONObject(new String(cipher.doFinal(Base64.decode(p.getString("data",""),Base64.NO_WRAP)),StandardCharsets.UTF_8));
    }
    static byte[] read(InputStream input) throws IOException {
        if(input==null) throw new IOException("无法打开文件");
        try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];
            int n;
            while((n=in.read(buf))!=-1) {
                if(out.size()+n>MAX) throw new IOException("订阅文件超过 4 MB");
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    static byte[] fetch(String url) throws IOException {
        if(!url.startsWith("https://")) throw new IOException("订阅仅支持 HTTPS");
        HttpsURLConnection h=null;
        try {
            h=(HttpsURLConnection)new URL(url).openConnection(Proxy.NO_PROXY);
            h.setInstanceFollowRedirects(false);
            h.setConnectTimeout(10000);
            h.setReadTimeout(15000);
            h.setUseCaches(false);
            h.setRequestProperty("User-Agent","clash.meta/1.19.36");
            if(h.getResponseCode()!=200) throw new IOException();
            return read(h.getInputStream());
        } catch(Exception e) { throw new IOException("下载失败，请检查 HTTPS 地址或改为文件导入"); }
        finally { if(h!=null) h.disconnect(); }
    }
    static JSONArray parse(byte[] data) throws Exception {
        if(data.length>MAX) throw new IOException("最多 4 MB");
        String line=new String(data,StandardCharsets.UTF_8).trim();
        if(line.matches("(?i)(https?|socks5)://[^\\s]+")) {
            try {
                URI uri=URI.create(line);
                if(uri.getUserInfo()==null && uri.getHost()!=null && uri.getPort()>0 && uri.getPort()<=65535) {
                    boolean tls="https".equalsIgnoreCase(uri.getScheme());
                    String type="socks5".equalsIgnoreCase(uri.getScheme())?"socks5":"http";
                    String name=uri.getFragment()==null?uri.getHost()+":"+uri.getPort():uri.getFragment();
                    JSONObject proxy=new JSONObject().put("type",type).put("server",uri.getHost())
                        .put("port",uri.getPort()).put("name",name).put("tls",tls);
                    return new JSONArray().put(proxy);
                }
            } catch(IllegalArgumentException ignored) {}
        }
        String res=invoke(1,0,data);
        if(!res.startsWith("[") || res.equals("[]")) throw new IOException("未找到支持的节点，请检查 proxies 列表");
        return new JSONArray(res);
    }
}
