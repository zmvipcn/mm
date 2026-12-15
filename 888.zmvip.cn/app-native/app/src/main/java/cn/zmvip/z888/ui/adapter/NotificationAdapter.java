package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Notification;
import cn.zmvip.z888.utils.DateUtils;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {
    
    private List<Notification> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(Notification notification);
    }
    
    public void setData(List<Notification> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Notification item = data.get(position);
        
        holder.tvTitle.setText(item.getTitle());
        holder.tvContent.setText(item.getContent());
        
        // 显示产品名称（如果有）
        if (item.getProductName() != null && !item.getProductName().isEmpty()) {
            holder.tvProductName.setText(item.getProductName());
            holder.tvProductName.setVisibility(View.VISIBLE);
        } else {
            holder.tvProductName.setVisibility(View.GONE);
        }
        
        // 设置时间格式
        if (item.getCreatedAt() != null && !item.getCreatedAt().isEmpty()) {
            holder.tvTime.setText(DateUtils.formatListTime(item.getCreatedAt()));
        } else {
            holder.tvTime.setText("");
        }
        
        // 设置未读红点
        holder.vUnreadDot.setVisibility(item.isRead() ? View.GONE : View.VISIBLE);
        
        // 根据类型设置不同的图标
        String type = item.getType();
        if ("friend_request".equals(type) || "friend_accepted".equals(type)) {
            holder.ivIcon.setImageResource(R.drawable.ic_friends);
        } else if ("transfer_confirm".equals(type) || "transfer_pending".equals(type) || 
                   "transfer_confirmed".equals(type) || "transfer_cancelled".equals(type)) {
            holder.ivIcon.setImageResource(R.drawable.ic_transfer);
        } else if ("invest_confirm".equals(type) || "investor_change_request".equals(type) ||
                   "investor_change_confirmed".equals(type) || "investor_change_rejected".equals(type) ||
                   "investor_change_cancelled".equals(type)) {
            holder.ivIcon.setImageResource(R.drawable.ic_invest);
        } else if ("delete_request".equals(type) || "delete_confirmed".equals(type) ||
                   "delete_cancelled".equals(type)) {
            holder.ivIcon.setImageResource(R.drawable.ic_notification);
        } else {
            holder.ivIcon.setImageResource(R.drawable.ic_notification);
        }
        
        holder.itemView.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onItemClick(item);
            }
        });
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivIcon;
        TextView tvTitle;
        TextView tvContent;
        TextView tvProductName;
        TextView tvTime;
        View vUnreadDot;
        
        ViewHolder(View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivIcon);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvContent = itemView.findViewById(R.id.tvContent);
            tvProductName = itemView.findViewById(R.id.tvProductName);
            tvTime = itemView.findViewById(R.id.tvTime);
            vUnreadDot = itemView.findViewById(R.id.vUnreadDot);
        }
    }
}
