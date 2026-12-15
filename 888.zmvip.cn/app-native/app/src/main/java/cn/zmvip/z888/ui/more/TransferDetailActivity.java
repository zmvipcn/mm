package cn.zmvip.z888.ui.more;

import android.os.Bundle;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;

public class TransferDetailActivity extends BaseActivity {
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        
        setTitle("转账详情");
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
