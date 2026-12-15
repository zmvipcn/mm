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
import java.util.Map;

import cn.zmvip.z888.R;
import cn.zmvip.z888.utils.FormatUtils;

public class InvestorAssetAdapter extends RecyclerView.Adapter<InvestorAssetAdapter.ViewHolder> {
    
    private List<Map<String, Object>> data = new ArrayList<>();
    
    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_investor_asset, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);
        
        holder.tvDate.setText(getString(item, "date"));
        holder.tvNetValue.setText(String.format("%.5f", getDouble(item, "net_value")));
        holder.tvShares.setText(FormatUtils.formatShares(getDouble(item, "shares")));
        holder.tvPrincipal.setText("¥" + FormatUtils.formatMoney(getDouble(item, "principal")));
        holder.tvTotalAsset.setText("¥" + FormatUtils.formatMoney(getDouble(item, "total_asset")));
        
        Object dailyProfitObj = item.get("daily_profit");
        if (dailyProfitObj != null) {
            double dailyProfit = ((Number) dailyProfitObj).doubleValue();
            holder.tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
            holder.tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
        } else {
            holder.tvDailyProfit.setText("-");
            holder.tvDailyProfit.setTextColor(Color.parseColor("#757575"));
        }
        
        Object dailyRateObj = item.get("daily_rate");
        if (dailyRateObj != null) {
            double dailyRate = ((Number) dailyRateObj).doubleValue();
            holder.tvDailyRate.setText(FormatUtils.formatPercentWithSign(dailyRate));
            holder.tvDailyRate.setTextColor((int) FormatUtils.getColorByValue(dailyRate));
        } else {
            holder.tvDailyRate.setText("-");
            holder.tvDailyRate.setTextColor(Color.parseColor("#757575"));
        }
    }
    
    private String getString(Map<String, Object> map, String key) {
        Object obj = map.get(key);
        return obj != null ? obj.toString() : "";
    }
    
    private double getDouble(Map<String, Object> map, String key) {
        Object obj = map.get(key);
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue();
        }
        return 0;
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate;
        TextView tvNetValue;
        TextView tvShares;
        TextView tvPrincipal;
        TextView tvTotalAsset;
        TextView tvDailyProfit;
        TextView tvDailyRate;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvNetValue = itemView.findViewById(R.id.tvNetValue);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvPrincipal = itemView.findViewById(R.id.tvPrincipal);
            tvTotalAsset = itemView.findViewById(R.id.tvTotalAsset);
            tvDailyProfit = itemView.findViewById(R.id.tvDailyProfit);
            tvDailyRate = itemView.findViewById(R.id.tvDailyRate);
        }
    }
}
