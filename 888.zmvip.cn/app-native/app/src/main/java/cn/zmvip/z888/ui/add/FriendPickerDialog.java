package cn.zmvip.z888.ui.add;

import android.app.AlertDialog;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cn.zmvip.z888.model.Friend;

public final class FriendPickerDialog {

    public interface OnPick {
        void onPick(Friend friend);
    }

    private FriendPickerDialog() {
    }

    public static void show(Context context, List<Friend> friends, int selfId, String title, OnPick onPick) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 16);
        container.setPadding(pad, dp(context, 8), pad, 0);

        EditText search = new EditText(context);
        search.setHint("搜索好友");
        search.setSingleLine(true);
        search.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(search);

        TextView empty = new TextView(context);
        empty.setText("未找到好友");
        empty.setPadding(0, dp(context, 16), 0, dp(context, 16));
        empty.setVisibility(android.view.View.GONE);
        container.addView(empty);

        ListView listView = new ListView(context);
        listView.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 320)));
        container.addView(listView);

        List<Friend> filtered = new ArrayList<>();
        List<String> names = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_list_item_1, names);
        listView.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(container)
                .setNegativeButton("取消", null)
                .create();

        Runnable applyFilter = () -> {
            String keyword = search.getText() == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
            filtered.clear();
            names.clear();
            for (Friend friend : friends) {
                String label = displayName(friend, selfId);
                String idText = String.valueOf(friend.getId());
                if (keyword.isEmpty()
                        || label.toLowerCase(Locale.ROOT).contains(keyword)
                        || idText.contains(keyword)) {
                    filtered.add(friend);
                    names.add(label);
                }
            }
            adapter.notifyDataSetChanged();
            boolean isEmpty = filtered.isEmpty();
            empty.setVisibility(isEmpty ? android.view.View.VISIBLE : android.view.View.GONE);
            listView.setVisibility(isEmpty ? android.view.View.GONE : android.view.View.VISIBLE);
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter.run();
            }
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= filtered.size()) {
                return;
            }
            Friend friend = filtered.get(position);
            dialog.dismiss();
            onPick.onPick(friend);
        });

        applyFilter.run();
        dialog.show();
    }

    private static String displayName(Friend friend, int selfId) {
        String name = friend.getDisplayName();
        if (friend.getId() == selfId) {
            name += "（本人）";
        }
        return name;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
