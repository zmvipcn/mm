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
import cn.zmvip.z888.model.Transfer;
import cn.zmvip.z888.utils.FormatUtils;

public class TransferAdapter extends RecyclerView.Adapter<TransferAdapter.ViewHolder> {
    
    private List<Transfer> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(Transfer transfer);
    }
    
    public void setData(List<Transfer> data) {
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
                .inflate(R.layout.item_transfer, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Transfer item = data.get(position);
        
        holder.tvName.setText(item.isIn() ? item.getFromName() : item.getToName());
        holder.tvType.setText(item.isIn() ? "买入" : "赎回");
        holder.tvType.setBackgroundResource(item.isIn() ? R.color.green : R.color.orange);
        
        if (item.getProductId() != null && !item.getProductId().isEmpty()) {
            holder.tvProductId.setText(item.getProductId());
            holder.tvProductId.setVisibility(View.VISIBLE);
        } else {
            holder.tvProductId.setVisibility(View.GONE);
        }
        
        holder.tvAmount.setText("¥" + FormatUtils.formatMoney(item.getAmount()));
        holder.tvShares.setText(FormatUtils.formatShares(item.getShares()) + "份");
        holder.tvRemainingShares.setText(FormatUtils.formatShares(item.getRemainingShares()) + "份");
        holder.tvPricePerShare.setText(String.format("%.5f", item.getPricePerShare()));
        holder.tvDate.setText(FormatUtils.formatDate(item.getTransferDate()));
        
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
        TextView tvName;
        TextView tvType;
        TextView tvProductId;
        TextView tvAmount;
        TextView tvShares;
        TextView tvRemainingShares;
        TextView tvPricePerShare;
        TextView tvDate;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvType = itemView.findViewById(R.id.tvType);
            tvProductId = itemView.findViewById(R.id.tvProductId);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvRemainingShares = itemView.findViewById(R.id.tvRemainingShares);
            tvPricePerShare = itemView.findViewById(R.id.tvPricePerShare);
            tvDate = itemView.findViewById(R.id.tvDate);
        }
    }
}
