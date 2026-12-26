package io.github.yangdongle668.lp1;

import android.app.AlertDialog;
import android.content.ClipData;
import android.net.Uri;
import android.os.Bundle;
import java.util.*;

public final class ReceiveActivity extends MainActivity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(!Admin.locked(this) || !Admin.COPY.equals(getIntent().getAction())) { finish(); return; }
        ClipData clip=getIntent().getClipData();
        if(clip==null || clip.getItemCount()<1 || clip.getItemCount()>256) { finish(); return; }
        List<Uri> parts=new ArrayList<>();
        for(int i=0;i<clip.getItemCount();i++) {
            Uri u=clip.getItemAt(i).getUri();
            if(u==null || !"content".equals(u.getScheme()) ||
                !(getPackageName()+".transfer").equals(u.getHost()) || u.getUserInfo()==null ||
                !u.getUserInfo().matches("[0-9]+") || !u.getPath().startsWith("/packages/")) {
                finish(); return;
            }
            parts.add(u);
        }
        if(state==null) new AlertDialog.Builder(this).setTitle("接收安装文件")
            .setMessage("仅在你刚从个人区 LP1 发起传输时确认。共 "+parts.size()+" 个文件，将替换工作区保存的副本。安装需要另行确认。")
            .setPositiveButton("接收",(x,y)->receive(parts))
            .setNegativeButton("取消",(x,y)->finish()).setOnCancelListener(x->finish()).show();
    }
}
