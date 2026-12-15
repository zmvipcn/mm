package cn.zmvip.z888.ui.more;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Product;
import cn.zmvip.z888.ui.adapter.ProductAdapter;

public class FundProductsActivity extends AppCompatActivity {
    
    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipeRefresh;
    private ProductAdapter adapter;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fund_products);
        
        ImageView ivBack = findViewById(R.id.ivBack);
        ivBack.setOnClickListener(v -> finish());
        
        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setOnRefreshListener(this::loadData);
        
        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter();
        recyclerView.setAdapter(adapter);
        
        loadData();
    }
    
    private void loadData() {
        swipeRefresh.setRefreshing(true);
        
        new Thread(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.getProducts();
                if (response.isSuccess() && response.getData() != null) {
                    List<Product> products = new ArrayList<>();
                    for (Map<String, Object> item : response.getData()) {
                        Product product = new Product();
                        product.setId(((Number) item.get("id")).intValue());
                        product.setName((String) item.get("name"));
                        product.setProductType((String) item.get("product_type"));
                        product.setDividendMethod((String) item.get("dividend_method"));
                        Object ratioObj = item.get("dividend_ratio");
                        if (ratioObj instanceof Number) {
                            product.setDividendRatio(((Number) ratioObj).doubleValue());
                        }
                        Object statusObj = item.get("status");
                        if (statusObj instanceof Number) {
                            product.setStatus(((Number) statusObj).intValue());
                        }
                        product.setRemark((String) item.get("remark"));
                        Object sortOrderObj = item.get("sort_order");
                        if (sortOrderObj instanceof Number) {
                            product.setSortOrder(((Number) sortOrderObj).intValue());
                        }
                        product.setDisplayName((String) item.get("display_name"));
                        Object userStatusObj = item.get("user_status");
                        if (userStatusObj instanceof Number) {
                            product.setUserStatus(((Number) userStatusObj).intValue());
                        }
                        Object canDisableObj = item.get("can_disable");
                        if (canDisableObj instanceof Number) {
                            product.setCanDisable(((Number) canDisableObj).intValue());
                        }
                        products.add(product);
                    }
                    
                    runOnUiThread(() -> {
                        adapter.setData(products);
                        swipeRefresh.setRefreshing(false);
                    });
                } else {
                    runOnUiThread(() -> {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                        swipeRefresh.setRefreshing(false);
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    Toast.makeText(this, "加载失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    swipeRefresh.setRefreshing(false);
                });
            }
        }).start();
    }
}
