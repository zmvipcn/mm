package cn.zmvip.z888.ui.adapter;

import android.graphics.Color;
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

public class AssetAdapter extends RecyclerView.Adapter<AssetAdapter.ViewHolder> {
    
    private List<DailyAsset> data = new ArrayList<>();
    private OnItemLongClickListener onItemLongClickListener;
    
    public interface OnItemLongClickListener {
        void onItemLongClick(DailyAsset asset, int position);
    }
    
    public void setOnItemLongClickListener(OnItemLongClickListener listener) {
        this.onItemLongClickListener = listener;
    }
    
    public void setData(List<DailyAsset> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_asset, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DailyAsset item = data.get(position);
        
        holder.tvDate.setText(item.getAssetDate());
        holder.tvTotalAsset.setText("¥" + FormatUtils.formatMoney(item.getTotalAsset()));
        
        holder.tvNetValue.setText(String.format("%.5f", item.getNetValue()));
        
        Double calculatedDailyProfit = item.getCalculatedDailyProfit();
        double dailyProfit = calculatedDailyProfit != null ? calculatedDailyProfit : item.getDailyProfit();
        holder.tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
        holder.tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
        
        Double calculatedDailyRate = item.getCalculatedDailyRate();
        double dailyRate = calculatedDailyRate != null ? calculatedDailyRate : item.getDailyRate();
        holder.tvDailyRate.setText(FormatUtils.formatPercentWithSign(dailyRate));
        holder.tvDailyRate.setTextColor((int) FormatUtils.getColorByValue(dailyRate));
        
        Double shanghaiRate = item.getShanghaiIndexRate();
        if (shanghaiRate != null) {
            holder.tvShanghaiIndex.setText(FormatUtils.formatPercentWithSign(shanghaiRate));
            holder.tvShanghaiIndex.setTextColor((int) FormatUtils.getColorByValue(shanghaiRate));
        } else {
            holder.tvShanghaiIndex.setText("-");
            holder.tvShanghaiIndex.setTextColor(Color.parseColor("#757575"));
        }
        
        holder.itemView.setOnLongClickListener(v -> {
            if (onItemLongClickListener != null) {
                onItemLongClickListener.onItemLongClick(item, position);
            }
            return true;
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
        TextView tvShanghaiIndex;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvTotalAsset = itemView.findViewById(R.id.tvTotalAsset);
            tvNetValue = itemView.findViewById(R.id.tvNetValue);
            tvDailyProfit = itemView.findViewById(R.id.tvDailyProfit);
            tvDailyRate = itemView.findViewById(R.id.tvDailyRate);
            tvShanghaiIndex = itemView.findViewById(R.id.tvShanghaiIndex);
        }
    }
}
