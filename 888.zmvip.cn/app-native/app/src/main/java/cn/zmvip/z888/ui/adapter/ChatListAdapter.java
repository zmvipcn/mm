package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.utils.DateUtils;

public class ChatListAdapter extends RecyclerView.Adapter<ChatListAdapter.ViewHolder> {
    
    private List<Friend> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    private SimpleDateFormat fullDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    
    public interface OnItemClickListener {
        void onItemClick(Friend friend);
    }
    
    public void setData(List<Friend> data) {
        this.data = data != null ? new ArrayList<>(data) : new ArrayList<>();
        
        Collections.sort(this.data, new Comparator<Friend>() {
            @Override
            public int compare(Friend a, Friend b) {
                String timeA = a.getLastMessageTime();
                String timeB = b.getLastMessageTime();
                
                if (a.isSelf()) return -1;
                if (b.isSelf()) return 1;
                
                if (timeA == null || timeA.isEmpty()) return 1;
                if (timeB == null || timeB.isEmpty()) return -1;
                
                try {
                    Date dateA = fullDateFormat.parse(timeA);
                    Date dateB = fullDateFormat.parse(timeB);
                    if (dateA != null && dateB != null) {
                        return dateB.compareTo(dateA);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                
                return 0;
            }
        });
        
        notifyDataSetChanged();
    }
    
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_list, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Friend item = data.get(position);
        
        holder.tvName.setText(item.getDisplayName());
        
        // 处理最新消息显示 - 判断是否是文件链接
        String lastMessage = item.getStatus() != null ? item.getStatus() : "";
        if (lastMessage.startsWith("http://") || lastMessage.startsWith("https://")) {
            // 判断文件类型
            String lowerMessage = lastMessage.toLowerCase();
            if (lowerMessage.endsWith(".jpg") || lowerMessage.endsWith(".jpeg") || 
                lowerMessage.endsWith(".png") || lowerMessage.endsWith(".gif") || 
                lowerMessage.endsWith(".bmp") || lowerMessage.endsWith(".webp")) {
                holder.tvLastMessage.setText("[图片]");
            } else if (lowerMessage.endsWith(".mp4") || lowerMessage.endsWith(".avi") || 
                      lowerMessage.endsWith(".mov") || lowerMessage.endsWith(".mkv") || 
                      lowerMessage.endsWith(".flv")) {
                holder.tvLastMessage.setText("[视频]");
            } else {
                holder.tvLastMessage.setText("[文件]");
            }
        } else {
            holder.tvLastMessage.setText(lastMessage);
        }
        
        // 使用新的时间格式化工具
        if (item.getLastMessageTime() != null && !item.getLastMessageTime().isEmpty()) {
            holder.tvTime.setText(DateUtils.formatListTime(item.getLastMessageTime()));
        } else {
            holder.tvTime.setText("");
        }
        
        if (item.getAvatar() != null && !item.getAvatar().isEmpty()) {
            try {
                String avatarUrl = item.getAvatar();
                if (!avatarUrl.startsWith("http")) {
                    avatarUrl = cn.zmvip.z888.api.ApiConfig.BASE_URL + avatarUrl;
                }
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
        
        int unreadCount = item.getUnreadCount();
        if (unreadCount > 0) {
            holder.tvUnread.setVisibility(View.VISIBLE);
            holder.tvUnread.setText(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
        } else {
            holder.tvUnread.setVisibility(View.GONE);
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
        ImageView ivAvatar;
        TextView tvName;
        TextView tvLastMessage;
        TextView tvTime;
        TextView tvUnread;
        
        ViewHolder(View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvUnread = itemView.findViewById(R.id.tvUnread);
        }
    }
}
