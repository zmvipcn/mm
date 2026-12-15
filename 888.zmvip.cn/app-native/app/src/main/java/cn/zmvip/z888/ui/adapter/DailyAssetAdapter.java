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
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.utils.FormatUtils;

public class DailyAssetAdapter extends RecyclerView.Adapter<DailyAssetAdapter.ViewHolder> {
    
    private List<DailyAsset> data = new ArrayList<>();
    private OnDeleteClickListener onDeleteClickListener;
    
    public interface OnDeleteClickListener {
        void onDeleteClick(DailyAsset asset);
    }
    
    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.onDeleteClickListener = listener;
    }
    
    public void setData(List<DailyAsset> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_daily_asset, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DailyAsset asset = data.get(position);
        
        holder.tvDate.setText(asset.getAssetDate());
        holder.tvTotalAsset.setText("¥" + FormatUtils.formatMoney(asset.getTotalAsset()));
        holder.tvNetValue.setText(FormatUtils.formatMoney(asset.getNetValue()));
        holder.tvDailyProfit.setText((asset.getDailyProfit() >= 0 ? "+" : "") + "¥" + FormatUtils.formatMoney(asset.getDailyProfit()));
        holder.tvDailyRate.setText((asset.getDailyRate() >= 0 ? "+" : "") + FormatUtils.formatPercent(asset.getDailyRate()));
        holder.tvSHIndex.setText("---");
        
        if (asset.getDailyProfit() >= 0) {
            holder.tvDailyProfit.setTextColor(holder.itemView.getContext().getResources().getColor(android.R.color.holo_green_dark));
            holder.tvDailyRate.setTextColor(holder.itemView.getContext().getResources().getColor(android.R.color.holo_green_dark));
        } else {
            holder.tvDailyProfit.setTextColor(holder.itemView.getContext().getResources().getColor(android.R.color.holo_red_dark));
            holder.tvDailyRate.setTextColor(holder.itemView.getContext().getResources().getColor(android.R.color.holo_red_dark));
        }
        
        holder.tvDelete.setOnClickListener(v -> {
            if (onDeleteClickListener != null) {
                onDeleteClickListener.onDeleteClick(asset);
            }
        });
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate;
        TextView tvTotalAsset;
        TextView tvNetValue;
        TextView tvDailyProfit;
        TextView tvDailyRate;
        TextView tvSHIndex;
        TextView tvDelete;
        
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvTotalAsset = itemView.findViewById(R.id.tvTotalAsset);
            tvNetValue = itemView.findViewById(R.id.tvNetValue);
            tvDailyProfit = itemView.findViewById(R.id.tvDailyProfit);
            tvDailyRate = itemView.findViewById(R.id.tvDailyRate);
            tvSHIndex = itemView.findViewById(R.id.tvSHIndex);
            tvDelete = itemView.findViewById(R.id.tvDelete);
        }
    }
}
