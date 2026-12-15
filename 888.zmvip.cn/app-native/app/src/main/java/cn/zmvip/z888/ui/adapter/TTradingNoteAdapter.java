package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.TTradingNote;

public class TTradingNoteAdapter extends RecyclerView.Adapter<TTradingNoteAdapter.ViewHolder> {
    
    private List<TTradingNote> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(TTradingNote note);
    }
    
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    public void setData(List<TTradingNote> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_t_trading_note, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TTradingNote item = data.get(position);
        
        holder.tvStockCode.setText(item.getStockCode());
        holder.tvStockName.setText(item.getStockName() != null ? item.getStockName() : "");
        holder.tvTitle.setText(item.getTitle() != null ? item.getTitle() : "");
        holder.tvContent.setText(item.getContent() != null ? item.getContent() : "");
        holder.tvTags.setText(item.getTags() != null ? item.getTags() : "");
        
        String createdAt = item.getCreatedAt();
        if (createdAt != null && createdAt.length() >= 10) {
            holder.tvCreatedAt.setText(createdAt.substring(0, 10));
        } else {
            holder.tvCreatedAt.setText("");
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
        TextView tvStockCode;
        TextView tvStockName;
        TextView tvTitle;
        TextView tvContent;
        TextView tvTags;
        TextView tvCreatedAt;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvStockCode = itemView.findViewById(R.id.tvStockCode);
            tvStockName = itemView.findViewById(R.id.tvStockName);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvContent = itemView.findViewById(R.id.tvContent);
            tvTags = itemView.findViewById(R.id.tvTags);
            tvCreatedAt = itemView.findViewById(R.id.tvCreatedAt);
        }
    }
}
