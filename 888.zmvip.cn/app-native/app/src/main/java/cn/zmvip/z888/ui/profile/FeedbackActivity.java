package cn.zmvip.z888.ui.profile;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.adapter.FeedbackAdapter;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Feedback;
import cn.zmvip.z888.utils.PreferenceManager;

public class FeedbackActivity extends BaseActivity {

    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputLayout tilFeedbackType;
    private AutoCompleteTextView etFeedbackType;
    private TextInputEditText etTitle;
    private TextInputEditText etContent;
    private MaterialButton btnSubmit;
    private View progressBar;
    private ScrollView scrollFeedback;
    private RecyclerView rvFeedbackList;
    private TextView tvListTitle;
    private TextView tvEmpty;
    private View llSubmitFeedback;

    private TextView tvTabHelpDocs, tvTabFeedback;
    private ProgressBar progressBarHelp;
    private RecyclerView rvHelpDocs;
    private TextView tvHelpEmpty;
    private HorizontalScrollView horizontalScrollCatTags;
    private LinearLayout llCatTags;

    private ExecutorService executor;
    private boolean isAdmin;
    private String selectedType = "other";
    private FeedbackAdapter adapter;
    private boolean currentTabIsHelp = true;

    private List<Map<String, Object>> allCategories = new ArrayList<>();
    private List<Map<String, Object>> allDocs = new ArrayList<>();
    private int selectedCatId = 0;

    private static final String[] FEEDBACK_TYPES = {"Bug反馈", "功能建议", "问题咨询", "其他"};
    private static final String[] FEEDBACK_TYPE_VALUES = {"bug", "suggestion", "question", "other"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feedback);

        isAdmin = PreferenceManager.isAdmin();

        executor = Executors.newSingleThreadExecutor();

        initViews();
        setupNavigation();
        setupFeedbackType();
        setupTabs();
        setupListeners();
        loadHelpDocs();
        loadFeedbackList();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tilFeedbackType = findViewById(R.id.tilFeedbackType);
        etFeedbackType = findViewById(R.id.etFeedbackType);
        etTitle = findViewById(R.id.etTitle);
        etContent = findViewById(R.id.etContent);
        btnSubmit = findViewById(R.id.btnSubmit);
        progressBar = findViewById(R.id.progressBar);
        scrollFeedback = findViewById(R.id.scrollFeedback);
        rvFeedbackList = findViewById(R.id.rvFeedbackList);
        tvListTitle = findViewById(R.id.tvListTitle);
        tvEmpty = findViewById(R.id.tvEmpty);
        llSubmitFeedback = findViewById(R.id.llSubmitFeedback);

        tvTabHelpDocs = findViewById(R.id.tvTabHelpDocs);
        tvTabFeedback = findViewById(R.id.tvTabFeedback);

        progressBarHelp = findViewById(R.id.progressBarHelp);
        rvHelpDocs = findViewById(R.id.rvHelpDocs);
        tvHelpEmpty = findViewById(R.id.tvHelpEmpty);
        horizontalScrollCatTags = findViewById(R.id.horizontalScrollCatTags);
        llCatTags = findViewById(R.id.llCatTags);

        if (isAdmin) {
            tvTitle.setText("用户反馈管理");
            tvListTitle.setText("用户反馈列表");
            llSubmitFeedback.setVisibility(View.GONE);
        } else {
            tvTitle.setText("帮助与反馈");
            tvListTitle.setText("我的反馈记录");
            llSubmitFeedback.setVisibility(View.VISIBLE);
        }

        rvFeedbackList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FeedbackAdapter(this, isAdmin);
        rvFeedbackList.setAdapter(adapter);

        rvHelpDocs.setLayoutManager(new LinearLayoutManager(this));
    }

    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }

    private void setupFeedbackType() {
        if (!isAdmin) {
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, FEEDBACK_TYPES);
            etFeedbackType.setAdapter(adapter);
            etFeedbackType.setText(FEEDBACK_TYPES[3], false);
            selectedType = FEEDBACK_TYPE_VALUES[3];

            etFeedbackType.setOnClickListener(v -> etFeedbackType.showDropDown());

            etFeedbackType.setOnItemClickListener((parent, view, position, id) -> {
                selectedType = FEEDBACK_TYPE_VALUES[position];
            });
        }
    }

    private void setupTabs() {
        if (tvTabHelpDocs != null) {
            tvTabHelpDocs.setOnClickListener(v -> switchToHelpTab());
        }
        if (tvTabFeedback != null) {
            tvTabFeedback.setOnClickListener(v -> switchToFeedbackTab());
        }
    }

    private void switchToHelpTab() {
        currentTabIsHelp = true;
        rvHelpDocs.setVisibility(View.VISIBLE);
        scrollFeedback.setVisibility(View.GONE);
        if (tvTabHelpDocs != null) {
            tvTabHelpDocs.setTextColor(getResources().getColor(android.R.color.white));
            tvTabHelpDocs.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabHelpDocs.setBackgroundResource(R.drawable.bg_tab_selected);
        }
        if (tvTabFeedback != null) {
            tvTabFeedback.setTextColor(getResources().getColor(R.color.text_secondary));
            tvTabFeedback.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabFeedback.setBackgroundResource(R.drawable.bg_tab_unselected);
        }
    }

    private void switchToFeedbackTab() {
        currentTabIsHelp = false;
        rvHelpDocs.setVisibility(View.GONE);
        scrollFeedback.setVisibility(View.VISIBLE);
        if (tvTabFeedback != null) {
            tvTabFeedback.setTextColor(getResources().getColor(android.R.color.white));
            tvTabFeedback.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabFeedback.setBackgroundResource(R.drawable.bg_tab_selected);
        }
        if (tvTabHelpDocs != null) {
            tvTabHelpDocs.setTextColor(getResources().getColor(R.color.text_secondary));
            tvTabHelpDocs.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabHelpDocs.setBackgroundResource(R.drawable.bg_tab_unselected);
        }
    }

    private void setupListeners() {
        if (!isAdmin) {
            btnSubmit.setOnClickListener(v -> submitFeedback());
        }
    }

    private void loadFeedbackList() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        executor.execute(() -> {
            try {
                ApiResponse<List<Feedback>> response = ApiService.getFeedbackList();
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);

                    if (response.isSuccess() && response.getData() != null) {
                        List<Feedback> list = response.getData();
                        if (list.isEmpty()) {
                            tvEmpty.setVisibility(View.VISIBLE);
                            adapter.setFeedbackList(null);
                        } else {
                            tvEmpty.setVisibility(View.GONE);
                            adapter.setFeedbackList(list);
                        }
                    } else {
                        Toast.makeText(this, response.getMessage() != null ? response.getMessage() : "加载失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "加载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void submitFeedback() {
        String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
        String content = etContent.getText() != null ? etContent.getText().toString().trim() : "";

        if (TextUtils.isEmpty(title)) {
            Toast.makeText(this, "请输入标题", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(content)) {
            Toast.makeText(this, "请输入内容", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSubmit.setEnabled(false);

        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.submitFeedback(title, content, selectedType);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);

                    if (response.isSuccess()) {
                        Toast.makeText(this, "提交成功", Toast.LENGTH_SHORT).show();
                        etTitle.setText("");
                        etContent.setText("");
                        loadFeedbackList();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);
                    Toast.makeText(this, "提交失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }

    private void loadHelpDocs() {
        if (executor == null || executor.isShutdown()) return;
        progressBarHelp.setVisibility(View.VISIBLE);
        rvHelpDocs.setVisibility(View.GONE);
        tvHelpEmpty.setVisibility(View.GONE);
        tvHelpEmpty.setText("暂无帮助文档");

        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getHelpDocs(0);
                runOnUiThread(() -> {
                    progressBarHelp.setVisibility(View.GONE);

                    if (response.isSuccess() && response.getData() != null) {
                        Map<String, Object> data = response.getData();
                        List<Map<String, Object>> cats = (List<Map<String, Object>>) data.get("categories");
                        List<Map<String, Object>> docs = (List<Map<String, Object>>) data.get("docs");

                        allCategories = cats != null ? cats : new ArrayList<>();
                        allDocs = docs != null ? docs : new ArrayList<>();

                        buildCatTagButtons();
                        showFilteredDocs();
                    } else {
                        tvHelpEmpty.setText("加载失败");
                        tvHelpEmpty.setVisibility(View.VISIBLE);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBarHelp.setVisibility(View.GONE);
                    tvHelpEmpty.setText("加载失败: " + e.getMessage());
                    tvHelpEmpty.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void buildCatTagButtons() {
        if (llCatTags == null || horizontalScrollCatTags == null) return;

        llCatTags.removeAllViews();

        if (allCategories.isEmpty() && allDocs.isEmpty()) {
            horizontalScrollCatTags.setVisibility(View.GONE);
            return;
        }
        horizontalScrollCatTags.setVisibility(View.VISIBLE);

        int tagHeight = (int) (32 * getResources().getDisplayMetrics().density);
        int paddingH = (int) (16 * getResources().getDisplayMetrics().density);
        int paddingV = (int) (4 * getResources().getDisplayMetrics().density);
        int marginEnd = (int) (8 * getResources().getDisplayMetrics().density);
        float textSize = 13f;

        addCatTagButton("全部", 0, tagHeight, paddingH, paddingV, marginEnd, textSize);

        for (Map<String, Object> cat : allCategories) {
            Number idObj = (Number) cat.get("id");
            String name = (String) cat.get("name");
            int catId = idObj != null ? idObj.intValue() : 0;
            addCatTagButton(name != null ? name : "", catId, tagHeight, paddingH, paddingV, marginEnd, textSize);
        }
    }

    private void addCatTagButton(String text, int catId, int height, int pH, int pV, int marginE, float tSize) {
        TextView tagBtn = new TextView(this);
        tagBtn.setText(text);
        tagBtn.setTextSize(tSize);
        tagBtn.setGravity(Gravity.CENTER);
        tagBtn.setPadding(pH, pV, pH, pV);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, height);
        lp.setMargins(0, 0, marginE, 0);
        tagBtn.setLayoutParams(lp);

        boolean isSelected = (selectedCatId == catId);
        if (isSelected) {
            tagBtn.setTextColor(ContextCompat.getColor(this, android.R.color.white));
            tagBtn.setBackgroundResource(R.drawable.bg_tab_selected);
            tagBtn.setTypeface(tagBtn.getTypeface(), android.graphics.Typeface.BOLD);
        } else {
            tagBtn.setTextColor(ContextCompat.getColor(this, R.color.primary));
            tagBtn.setBackgroundResource(R.drawable.bg_tag_outline);
            tagBtn.setTypeface(tagBtn.getTypeface(), android.graphics.Typeface.NORMAL);
        }

        tagBtn.setOnClickListener(v -> {
            selectedCatId = catId;
            buildCatTagButtons();
            showFilteredDocs();
        });

        llCatTags.addView(tagBtn);
    }

    private void showFilteredDocs() {
        List<Map<String, Object>> filtered;
        if (selectedCatId == 0) {
            filtered = allDocs;
        } else {
            filtered = new ArrayList<>();
            for (Map<String, Object> doc : allDocs) {
                Number cidObj = (Number) doc.get("category_id");
                int cid = cidObj != null ? cidObj.intValue() : 0;
                if (cid == selectedCatId) filtered.add(doc);
            }
        }

        if (filtered.isEmpty()) {
            tvHelpEmpty.setVisibility(View.VISIBLE);
            rvHelpDocs.setVisibility(View.GONE);
            tvHelpEmpty.setText(selectedCatId == 0 ? "暂无帮助文档" : "该分类暂无文档");
        } else {
            tvHelpEmpty.setVisibility(View.GONE);
            rvHelpDocs.setVisibility(View.VISIBLE);
            HelpDocAdapter hAdapter = new HelpDocAdapter(allCategories, filtered, selectedCatId);
            rvHelpDocs.setAdapter(hAdapter);
        }
    }

    private class HelpDocAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_CATEGORY = 0;
        private static final int TYPE_DOC = 1;

        private final List<Object> items;

        HelpDocAdapter(List<Map<String, Object>> categories, List<Map<String, Object>> docs, int filterCatId) {
            items = new ArrayList<>();

            Map<Integer, String> catNames = new HashMap<>();
            for (Map<String, Object> c : categories) {
                catNames.put(((Number) c.get("id")).intValue(), (String) c.get("name"));
            }

            if (filterCatId == 0) {
                Map<Integer, List<Map<String, Object>>> grouped = new HashMap<>();
                for (Map<String, Object> doc : docs) {
                    Number catIdObj = (Number) doc.get("category_id");
                    int catId = catIdObj != null ? catIdObj.intValue() : 0;
                    if (!grouped.containsKey(catId)) grouped.put(catId, new ArrayList<>());
                    grouped.get(catId).add(doc);
                }
                for (Map.Entry<Integer, List<Map<String, Object>>> entry : grouped.entrySet()) {
                    Map<String, Object> header = new HashMap<>();
                    String name = catNames.get(entry.getKey());
                    header.put("_type", "category");
                    header.put("_name", name != null ? name : "未分类");
                    items.add(header);
                    for (Map<String, Object> doc : entry.getValue()) {
                        items.add(doc);
                    }
                }
            } else {
                String name = catNames.get(filterCatId);
                Map<String, Object> header = new HashMap<>();
                header.put("_type", "category");
                header.put("_name", name != null ? name : "未分类");
                items.add(header);
                for (Map<String, Object> doc : docs) {
                    items.add(doc);
                }
            }
        }

        @Override
        public int getItemViewType(int position) {
            Object item = items.get(position);
            return (item instanceof Map && "category".equals(((Map)item).get("_type"))) ? TYPE_CATEGORY : TYPE_DOC;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            if (viewType == TYPE_CATEGORY) {
                return new CategoryHolder(getLayoutInflater().inflate(R.layout.item_help_category, parent, false));
            }
            return new DocHolder(getLayoutInflater().inflate(R.layout.item_help_doc, parent, false));
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (holder.getItemViewType() == TYPE_CATEGORY) {
                CategoryHolder ch = (CategoryHolder) holder;
                ch.tvCatName.setText((String) ((Map)items.get(position)).get("_name"));
            } else {
                DocHolder dh = (DocHolder) holder;
                Map<String, Object> doc = (Map<String, Object>) items.get(position);
                String title = (String) doc.get("title");
                String content = (String) doc.get("content");
                String categoryName = (String) doc.get("category_name");
                String createdAt = (String) doc.get("created_at");

                if (categoryName != null && !categoryName.isEmpty()) {
                    dh.tvCategoryName.setText(categoryName);
                    dh.tvCategoryName.setVisibility(View.VISIBLE);
                } else {
                    dh.tvCategoryName.setVisibility(View.GONE);
                }
                dh.tvHelpTitle.setText(title != null ? title : "");
                if (createdAt != null) dh.tvHelpDate.setText(createdAt.substring(0, 10));

                if (content != null && !content.isEmpty()) {
                    String preview = content.replaceAll("<[^>]+>", "");
                    if (preview.length() > 80) preview = preview.substring(0, 80) + "...";
                    dh.tvHelpPreview.setText(preview);
                    dh.tvHelpPreview.setVisibility(View.VISIBLE);
                    dh.tvExpandBtn.setVisibility(View.VISIBLE);
                    dh.llExpandArea.setVisibility(View.GONE);
                    dh.tvExpandBtn.setOnClickListener(v -> {
                        if (dh.llExpandArea.getVisibility() == View.GONE) {
                            dh.llExpandArea.setVisibility(View.VISIBLE);
                            dh.wvHelpContent.loadDataWithBaseURL(null, content, "text/html", "UTF-8", null);
                            dh.tvExpandBtn.setText("收起详情 ▲");
                        } else {
                            dh.llExpandArea.setVisibility(View.GONE);
                            dh.tvExpandBtn.setText("展开详情 ▼");
                        }
                    });
                } else {
                    dh.tvHelpPreview.setVisibility(View.GONE);
                    dh.tvExpandBtn.setVisibility(View.GONE);
                }
            }
        }

        @Override
        public int getItemCount() { return items.size(); }

        class CategoryHolder extends RecyclerView.ViewHolder {
            TextView tvCatName;
            CategoryHolder(View v) { super(v); tvCatName = v.findViewById(R.id.tvCategoryName); }
        }

        class DocHolder extends RecyclerView.ViewHolder {
            TextView tvCategoryName, tvHelpTitle, tvHelpPreview, tvHelpDate, tvExpandBtn;
            View llExpandArea;
            android.webkit.WebView wvHelpContent;
            DocHolder(View v) {
                super(v);
                tvCategoryName = v.findViewById(R.id.tvCategoryName);
                tvHelpTitle = v.findViewById(R.id.tvHelpTitle);
                tvHelpPreview = v.findViewById(R.id.tvHelpPreview);
                tvHelpDate = v.findViewById(R.id.tvHelpDate);
                tvExpandBtn = v.findViewById(R.id.tvExpandBtn);
                llExpandArea = v.findViewById(R.id.llExpandArea);
                wvHelpContent = v.findViewById(R.id.wvHelpContent);
            }
        }
    }
}
