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
import cn.zmvip.z888.model.TTradingNote;
import cn.zmvip.z888.ui.adapter.TTradingNoteAdapter;

public class TTradingActivity extends AppCompatActivity {
    
    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipeRefresh;
    private TTradingNoteAdapter adapter;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_t_trading);
        
        ImageView btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());
        
        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setOnRefreshListener(this::loadData);
        
        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TTradingNoteAdapter();
        recyclerView.setAdapter(adapter);
        
        loadData();
    }
    
    private void loadData() {
        swipeRefresh.setRefreshing(true);
        
        new Thread(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getTTradingNotes();
                if (response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    List<Map<String, Object>> notesMap = (List<Map<String, Object>>) data.get("notes");
                    
                    List<TTradingNote> notes = new ArrayList<>();
                    if (notesMap != null) {
                        for (Map<String, Object> item : notesMap) {
                            TTradingNote note = new TTradingNote();
                            note.setId(((Number) item.get("id")).intValue());
                            note.setUserId(((Number) item.get("user_id")).intValue());
                            note.setStockCode((String) item.get("stock_code"));
                            note.setStockName((String) item.get("stock_name"));
                            note.setTitle((String) item.get("title"));
                            note.setContent((String) item.get("content"));
                            note.setTags((String) item.get("tags"));
                            note.setStatus(((Number) item.get("status")).intValue());
                            note.setCreatedAt((String) item.get("created_at"));
                            note.setUpdatedAt((String) item.get("updated_at"));
                            notes.add(note);
                        }
                    }
                    
                    runOnUiThread(() -> {
                        adapter.setData(notes);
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
