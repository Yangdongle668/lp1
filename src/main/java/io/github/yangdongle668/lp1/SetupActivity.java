package io.github.yangdongle668.lp1;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.os.Bundle;
import java.util.List;

public final class SetupActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent request=getIntent();
        setResult(RESULT_CANCELED);
        if(DevicePolicyManager.ACTION_GET_PROVISIONING_MODE.equals(request.getAction())) {
            List<Integer> allowed=request.getIntegerArrayListExtra(DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES);
            int mode=DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE;
            if(allowed==null || allowed.contains(mode))
                setResult(RESULT_OK,new Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE,mode));
        } else if(DevicePolicyManager.ACTION_ADMIN_POLICY_COMPLIANCE.equals(request.getAction()) && Admin.work(this)) {
            try {
                Admin.configure(this);
                setResult(RESULT_OK);
            } catch(Exception e) {android.util.Log.w("LP1","Profile setup failed: "+e.getClass().getSimpleName());}
        }
        finish();
    }
}
