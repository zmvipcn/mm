package cn.zmvip.z888.ui.more;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import cn.zmvip.z888.R;

public class MoreMenuActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_more_menu);
        
        ImageView btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());
        
        View menuFundProduct = findViewById(R.id.menuFundProduct);
        menuFundProduct.setOnClickListener(v -> {
            Intent intent = new Intent(this, FundProductsActivity.class);
            startActivity(intent);
        });
        
        View menuMyInvestors = findViewById(R.id.menuMyInvestors);
        menuMyInvestors.setOnClickListener(v -> {
            Intent intent = new Intent(this, MyInvestorsActivity.class);
            startActivity(intent);
        });
        
        View menuHoldings = findViewById(R.id.menuHoldings);
        menuHoldings.setOnClickListener(v -> {
            Intent intent = new Intent(this, HoldingsActivity.class);
            startActivity(intent);
        });
    }
}
