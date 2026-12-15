package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cn.zmvip.z888.R;
import cn.zmvip.z888.utils.FormatUtils;

public class AssetRecordAdapter extends RecyclerView.Adapter<AssetRecordAdapter.ViewHolder> {
    
    private List<Map<String, Object>> data = new ArrayList<>();
    
    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_asset_record, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);
        
        if (item.containsKey("date")) {
            holder.tvDate.setText(item.get("date").toString());
        }
        
        if (item.containsKey("net_value")) {
            Object netValueObj = item.get("net_value");
            if (netValueObj instanceof Number) {
                double netValue = ((Number) netValueObj).doubleValue();
                holder.tvNetValue.setText(String.format("%.5f", netValue));
            }
        }
        
        if (item.containsKey("total_asset")) {
            Object totalAssetObj = item.get("total_asset");
            if (totalAssetObj instanceof Number) {
                double totalAsset = ((Number) totalAssetObj).doubleValue();
                holder.tvTotalAsset.setText("¥" + FormatUtils.formatMoney(totalAsset));
            }
        }
        
        if (item.containsKey("daily_profit")) {
            Object dailyProfitObj = item.get("daily_profit");
            if (dailyProfitObj != null && dailyProfitObj instanceof Number) {
                double dailyProfit = ((Number) dailyProfitObj).doubleValue();
                holder.tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
                holder.tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
            } else {
                holder.tvDailyProfit.setText("-");
            }
        }
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate;
        TextView tvNetValue;
        TextView tvTotalAsset;
        TextView tvDailyProfit;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvNetValue = itemView.findViewById(R.id.tvNetValue);
            tvTotalAsset = itemView.findViewById(R.id.tvTotalAsset);
            tvDailyProfit = itemView.findViewById(R.id.tvDailyProfit);
        }
    }
}
