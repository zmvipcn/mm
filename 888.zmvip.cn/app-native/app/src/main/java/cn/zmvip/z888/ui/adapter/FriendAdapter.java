package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Friend;

public class FriendAdapter extends RecyclerView.Adapter<FriendAdapter.ViewHolder> {
    
    private List<Friend> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(Friend friend);
        void onAccept(Friend friend);
        void onReject(Friend friend);
    }
    
    public void setData(List<Friend> data) {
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
                .inflate(R.layout.item_friend, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Friend item = data.get(position);
        
        holder.tvName.setText(item.getDisplayName());
        holder.tvId.setText("(" + item.getId() + ")");
        
        if (item.getSignature() != null && !item.getSignature().isEmpty()) {
            holder.tvSignature.setText(item.getSignature());
            holder.tvSignature.setVisibility(View.VISIBLE);
        } else {
            holder.tvSignature.setVisibility(View.GONE);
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
        
        boolean isPending = "pending".equals(item.getStatus());
        holder.btnAccept.setVisibility(isPending ? View.VISIBLE : View.GONE);
        holder.btnReject.setVisibility(isPending ? View.VISIBLE : View.GONE);
        
        holder.itemView.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onItemClick(item);
            }
        });
        
        holder.btnAccept.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onAccept(item);
            }
        });
        
        holder.btnReject.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onReject(item);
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
        TextView tvId;
        TextView tvSignature;
        com.google.android.material.button.MaterialButton btnAccept;
        com.google.android.material.button.MaterialButton btnReject;
        
        ViewHolder(View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvId = itemView.findViewById(R.id.tvId);
            tvSignature = itemView.findViewById(R.id.tvSignature);
            btnAccept = itemView.findViewById(R.id.btnAccept);
            btnReject = itemView.findViewById(R.id.btnReject);
        }
    }
}
