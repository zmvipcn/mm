package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.TodoItem;

public class TodoAdapter extends RecyclerView.Adapter<TodoAdapter.ViewHolder> {
    
    private List<TodoItem> data = new ArrayList<>();
    private OnTodoItemActionListener listener;
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    
    public interface OnTodoItemActionListener {
        void onAccept(TodoItem item);
        void onReject(TodoItem item);
        void onCancel(TodoItem item);
    }
    
    public void setOnTodoItemActionListener(OnTodoItemActionListener listener) {
        this.listener = listener;
    }
    
    public void setData(List<TodoItem> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_todo, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TodoItem item = data.get(position);
        int currentUserId = cn.zmvip.z888.utils.PreferenceManager.getUserId();
        
        holder.tvTitle.setText(item.getTitle());
        holder.tvContent.setText(item.getContent());
        
        // 显示产品名称（如果有）
        if (item.getProductName() != null && !item.getProductName().isEmpty()) {
            holder.tvProductName.setText(item.getProductName());
            holder.tvProductName.setVisibility(View.VISIBLE);
        } else {
            holder.tvProductName.setVisibility(View.GONE);
        }
        
        try {
            Date date = dateFormat.parse(item.getCreatedAt());
            if (date != null) {
                holder.tvTime.setText(cn.zmvip.z888.utils.DateUtils.formatMessageTime(item.getCreatedAt()));
            }
        } catch (Exception e) {
            holder.tvTime.setText(item.getCreatedAt());
        }
        
        String type = item.getType();
        boolean showActionButtons = "friend_request".equals(type) || "transfer_pending".equals(type) || "delete_request".equals(type) || "investor_change_request".equals(type);
        holder.llActionButtons.setVisibility(showActionButtons ? View.VISIBLE : View.GONE);
        
        if ("friend_request".equals(type)) {
            holder.ivAvatar.setImageResource(R.drawable.ic_friends);
            if (item.getAvatar() != null && !item.getAvatar().isEmpty()) {
                String avatarUrl = item.getAvatar();
                if (!avatarUrl.startsWith("http")) {
                    avatarUrl = cn.zmvip.z888.api.ApiConfig.BASE_URL + avatarUrl;
                }
                try {
                    Glide.with(holder.itemView.getContext())
                            .load(avatarUrl)
                            .placeholder(R.mipmap.ic_launcher_round)
                            .error(R.mipmap.ic_launcher_round)
                            .circleCrop()
                            .into(holder.ivAvatar);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            holder.btnAccept.setText("同意");
            holder.btnReject.setText("拒绝");
            holder.btnReject.setVisibility(View.VISIBLE);
            holder.btnAccept.setVisibility(View.VISIBLE);
        } else if ("transfer_pending".equals(type)) {
            holder.ivAvatar.setImageResource(R.drawable.ic_transfer);
            // 优先使用API返回的isInitiator字段（与网站逻辑一致）
            boolean isInitiator = item.isInitiator();
            if (isInitiator) {
                // 我是发起人，显示撤销按钮
                holder.btnAccept.setText("撤销");
                holder.btnReject.setVisibility(View.GONE);
                holder.btnAccept.setVisibility(View.VISIBLE);
            } else {
                // 我是接收人（基金经理），显示确认和拒绝按钮
                holder.btnAccept.setText("确认");
                holder.btnReject.setText("拒绝");
                holder.btnReject.setVisibility(View.VISIBLE);
                holder.btnAccept.setVisibility(View.VISIBLE);
            }
        } else if ("delete_request".equals(type)) {
            holder.ivAvatar.setImageResource(R.drawable.ic_add_transfer);
            if (item.getDeleteRequesterId() == currentUserId) {
                // 我是删除请求发起人，显示撤销按钮
                holder.btnAccept.setText("撤销");
                holder.btnReject.setVisibility(View.GONE);
                holder.btnAccept.setVisibility(View.VISIBLE);
            } else {
                // 我是接收人，显示确认删除和取消按钮
                holder.btnAccept.setText("确认删除");
                holder.btnReject.setText("取消");
                holder.btnReject.setVisibility(View.VISIBLE);
                holder.btnAccept.setVisibility(View.VISIBLE);
            }
        } else if ("investor_change_request".equals(type)) {
            holder.ivAvatar.setImageResource(R.drawable.ic_transfer);
            if (item.isInitiator()) {
                // 我是发起人（manager），显示撤销按钮
                holder.btnAccept.setText("撤销");
                holder.btnReject.setVisibility(View.GONE);
                holder.btnAccept.setVisibility(View.VISIBLE);
            } else {
                // 我是投资人（接收方），显示确认和拒绝
                holder.btnAccept.setText("确认");
                holder.btnReject.setText("拒绝");
                holder.btnReject.setVisibility(View.VISIBLE);
                holder.btnAccept.setVisibility(View.VISIBLE);
            }
        } else {
            holder.ivAvatar.setImageResource(R.drawable.ic_notification);
        }
        
        holder.btnAccept.setOnClickListener(v -> {
            if (listener != null) {
                // 优先使用API返回的isInitiator字段（与网站逻辑一致）
                boolean isInitiator = item.isInitiator();
                if ("transfer_pending".equals(type) && isInitiator) {
                    // 撤销转账
                    listener.onCancel(item);
                } else if ("delete_request".equals(type) && (item.isInitiator() || item.getDeleteRequesterId() == currentUserId)) {
                    // 撤销删除请求
                    listener.onCancel(item);
                } else if ("investor_change_request".equals(type) && item.isInitiator()) {
                    // 撤销投资人变更请求
                    listener.onCancel(item);
                } else {
                    // 确认操作
                    listener.onAccept(item);
                }
            }
        });
        
        holder.btnReject.setOnClickListener(v -> {
            if (listener != null) {
                listener.onReject(item);
            }
        });
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvTitle;
        TextView tvContent;
        TextView tvProductName;
        TextView tvTime;
        LinearLayout llActionButtons;
        Button btnAccept;
        Button btnReject;
        
        ViewHolder(View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvContent = itemView.findViewById(R.id.tvContent);
            tvProductName = itemView.findViewById(R.id.tvProductName);
            tvTime = itemView.findViewById(R.id.tvTime);
            llActionButtons = itemView.findViewById(R.id.llActionButtons);
            btnAccept = itemView.findViewById(R.id.btnAccept);
            btnReject = itemView.findViewById(R.id.btnReject);
        }
    }
}
