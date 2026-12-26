package io.github.yangdongle668.lp1vm;
import android.app.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public class Panel extends Activity {
    LinearLayout body;
    int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
    public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xff101124);
        body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22),dp(56),dp(22),dp(58));
        scroll.addView(body);
        setContentView(scroll);
        TextView title=label("LP1   /   VM      •      ALPHA 01",14,0xff92efe5);
        title.setCompoundDrawablesWithIntrinsicBounds(R.drawable.vm,0,0,0);
        title.setCompoundDrawablePadding(dp(14));
        title.setGravity(Gravity.CENTER_VERTICAL);
    }
    TextView label(String value,int size,int color){
        TextView t=new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0,dp(10),0,dp(10)); t.setLineSpacing(dp(4),1);
        body.addView(t);return t;
    }
    void note(String value){label(value,15,0xffc1c6df);}
    Button button(String name,boolean main,View.OnClickListener l){
        Button b=new Button(this);
        b.setText(name);b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(main?0xff111124:0xffececff);
        GradientDrawable shape=new GradientDrawable();shape.setCornerRadius(dp(16));
        shape.setColor(main?0xffb7afff:0xff272947);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff),shape,null));
        b.setOnClickListener(l);b.setMinHeight(dp(54));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=dp(10);body.addView(b,params);return b;
    }
}
