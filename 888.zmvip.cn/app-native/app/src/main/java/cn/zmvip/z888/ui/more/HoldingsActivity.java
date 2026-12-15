package cn.zmvip.z888.ui.more;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;

public class HoldingsActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextView tvMessage;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_holdings_simple);
        
        initViews();
        setupNavigation();
        
        if (tvMessage != null) {
            tvMessage.setText("功能正在开发中");
        }
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tvMessage = findViewById(R.id.tvMessage);
        
        if (tvTitle != null) {
            tvTitle.setText("交易持仓");
        }
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
}
