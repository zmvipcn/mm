package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import cn.zmvip.z888.model.ChatMessage;
import cn.zmvip.z888.utils.DateUtils;
import cn.zmvip.z888.utils.PreferenceManager;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.ViewHolder> {
    
    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;
    
    private List<ChatMessage> data = new ArrayList<>();
    private int currentUserId;
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    
    public void setData(List<ChatMessage> data, int currentUserId) {
        this.data = data != null ? new ArrayList<>(data) : new ArrayList<>();
        this.currentUserId = currentUserId;
        notifyDataSetChanged();
    }
    
    public void addMessage(ChatMessage message) {
        data.add(message);
        notifyItemInserted(data.size() - 1);
    }
    
    @Override
    public int getItemViewType(int position) {
        ChatMessage message = data.get(position);
        return message.getFromUserId() == currentUserId ? TYPE_SENT : TYPE_RECEIVED;
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layoutId = viewType == TYPE_SENT ? R.layout.item_message_sent : R.layout.item_message_received;
        View view = LayoutInflater.from(parent.getContext())
                .inflate(layoutId, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChatMessage item = data.get(position);
        
        boolean showTime = shouldShowTime(position);
        if (showTime) {
            holder.tvTime.setVisibility(View.VISIBLE);
            holder.tvTime.setText(DateUtils.formatMessageTime(item.getCreatedAt()));
        } else {
            holder.tvTime.setVisibility(View.GONE);
        }
        
        if (item.isText()) {
            holder.tvContent.setText(item.getContent());
            holder.tvContent.setVisibility(View.VISIBLE);
            holder.ivImage.setVisibility(View.GONE);
        } else if (item.isImage()) {
            holder.tvContent.setVisibility(View.GONE);
            holder.ivImage.setVisibility(View.VISIBLE);
            
            String imageUrl = item.getContent();
            android.util.Log.d("MessageAdapter", "Original image URL: " + imageUrl);
            
            if (imageUrl != null && !imageUrl.isEmpty()) {
                // 如果URL不是以http开头，就加上BASE_URL
                if (!imageUrl.startsWith("http")) {
                    if (imageUrl.startsWith("/")) {
                        imageUrl = cn.zmvip.z888.api.ApiConfig.BASE_URL + imageUrl;
                    } else {
                        imageUrl = cn.zmvip.z888.api.ApiConfig.BASE_URL + "/" + imageUrl;
                    }
                }
                
                // 添加token参数
                String token = PreferenceManager.getToken();
                if (token != null && !token.isEmpty()) {
                    if (imageUrl.contains("?")) {
                        imageUrl += "&token=" + token;
                    } else {
                        imageUrl += "?token=" + token;
                    }
                }
                
                android.util.Log.d("MessageAdapter", "Final image URL: " + imageUrl);
                
                try {
                    Glide.with(holder.itemView.getContext())
                            .load(imageUrl)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .error(android.R.drawable.ic_menu_gallery)
                            .into(holder.ivImage);
                } catch (Exception e) {
                    e.printStackTrace();
                    android.util.Log.e("MessageAdapter", "Failed to load image", e);
                }
            }
        } else if ("video".equals(item.getMessageType())) {
            holder.tvContent.setText("[视频]");
            holder.tvContent.setVisibility(View.VISIBLE);
            holder.ivImage.setVisibility(View.GONE);
        } else {
            holder.tvContent.setText("[文件]");
            holder.tvContent.setVisibility(View.VISIBLE);
            holder.ivImage.setVisibility(View.GONE);
        }
        
        if (holder.ivAvatar != null) {
            String avatarUrl = item.getFromUser() != null ? item.getFromUser().getAvatar() : null;
            if (avatarUrl != null && !avatarUrl.isEmpty()) {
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
        }
        
        if (holder.tvName != null) {
            holder.tvName.setText(item.getFromUser() != null ? item.getFromUser().getDisplayName() : "");
        }
    }
    
    private boolean shouldShowTime(int position) {
        if (position == 0) {
            return true;
        }
        
        try {
            Date currentDate = dateFormat.parse(data.get(position).getCreatedAt());
            Date previousDate = dateFormat.parse(data.get(position - 1).getCreatedAt());
            
            if (currentDate != null && previousDate != null) {
                long diffMinutes = (currentDate.getTime() - previousDate.getTime()) / (1000 * 60);
                return diffMinutes >= 3;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return false;
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    public ChatMessage getDataItem(int position) {
        if (position >= 0 && position < data.size()) {
            return data.get(position);
        }
        return null;
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTime;
        ImageView ivAvatar;
        TextView tvName;
        TextView tvContent;
        ImageView ivImage;
        LinearLayout layoutMessage;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvTime = itemView.findViewById(R.id.tvTime);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvContent = itemView.findViewById(R.id.tvContent);
            ivImage = itemView.findViewById(R.id.ivImage);
            layoutMessage = itemView.findViewById(R.id.layoutMessage);
        }
    }
}
