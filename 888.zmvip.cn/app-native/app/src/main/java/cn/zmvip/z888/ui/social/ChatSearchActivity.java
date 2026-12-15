package cn.zmvip.z888.ui.social;

import android.os.Bundle;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;

public class ChatSearchActivity extends BaseActivity {
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        
        setTitle("搜索聊天记录");
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
