package cn.zmvip.z888.ui.social;

import android.os.Bundle;


import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;

public class FriendDetailActivity extends BaseActivity {
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        
        setTitle("好友详情");
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
