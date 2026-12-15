package cn.zmvip.z888.adapter;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Feedback;
import cn.zmvip.z888.ui.profile.FeedbackDetailActivity;

public class FeedbackAdapter extends RecyclerView.Adapter<FeedbackAdapter.ViewHolder> {
    
    private Context context;
    private List<Feedback> feedbackList;
    private boolean isAdmin;
    
    public FeedbackAdapter(Context context, boolean isAdmin) {
        this.context = context;
        this.feedbackList = new ArrayList<>();
        this.isAdmin = isAdmin;
    }
    
    public void setFeedbackList(List<Feedback> list) {
        this.feedbackList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_feedback, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Feedback feedback = feedbackList.get(position);
        
        holder.tvTitle.setText(feedback.getTitle());
        holder.tvContent.setText(feedback.getContent());
        holder.tvType.setText(feedback.getTypeName());
        holder.tvStatus.setText(feedback.getStatusName());
        holder.tvDate.setText(feedback.getCreatedAt());
        
        if (isAdmin) {
            String userInfo = "";
            if (feedback.getRealName() != null && !feedback.getRealName().isEmpty()) {
                userInfo = feedback.getRealName();
            } else if (feedback.getUsername() != null && !feedback.getUsername().isEmpty()) {
                userInfo = feedback.getUsername();
            } else {
                userInfo = "用户ID: " + feedback.getUserId();
            }
            holder.tvUser.setText(userInfo);
            holder.tvUser.setVisibility(View.VISIBLE);
        } else {
            holder.tvUser.setVisibility(View.GONE);
        }
        
        String status = feedback.getStatus();
        if ("pending".equals(status)) {
            holder.tvStatus.setBackgroundColor(context.getResources().getColor(android.R.color.holo_orange_light));
        } else if ("processing".equals(status)) {
            holder.tvStatus.setBackgroundColor(context.getResources().getColor(android.R.color.holo_blue_light));
        } else if ("resolved".equals(status)) {
            holder.tvStatus.setBackgroundColor(context.getResources().getColor(android.R.color.holo_green_light));
        } else if ("closed".equals(status)) {
            holder.tvStatus.setBackgroundColor(context.getResources().getColor(android.R.color.darker_gray));
        } else {
            holder.tvStatus.setBackgroundColor(context.getResources().getColor(android.R.color.darker_gray));
        }
        holder.tvStatus.setTextColor(context.getResources().getColor(android.R.color.white));
        
        if (feedback.getAdminReply() != null && !feedback.getAdminReply().isEmpty()) {
            holder.llAdminReply.setVisibility(View.VISIBLE);
            holder.tvAdminReply.setText(feedback.getAdminReply());
        } else {
            holder.llAdminReply.setVisibility(View.GONE);
        }
        
        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, FeedbackDetailActivity.class);
            intent.putExtra("feedback_id", feedback.getId());
            context.startActivity(intent);
        });
    }
    
    @Override
    public int getItemCount() {
        return feedbackList.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        TextView tvContent;
        TextView tvType;
        TextView tvUser;
        TextView tvStatus;
        TextView tvDate;
        View llAdminReply;
        TextView tvAdminReply;
        
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvFeedbackTitle);
            tvContent = itemView.findViewById(R.id.tvFeedbackContent);
            tvType = itemView.findViewById(R.id.tvFeedbackType);
            tvUser = itemView.findViewById(R.id.tvFeedbackUser);
            tvStatus = itemView.findViewById(R.id.tvFeedbackStatus);
            tvDate = itemView.findViewById(R.id.tvFeedbackDate);
            llAdminReply = itemView.findViewById(R.id.llAdminReply);
            tvAdminReply = itemView.findViewById(R.id.tvAdminReply);
        }
    }
}
