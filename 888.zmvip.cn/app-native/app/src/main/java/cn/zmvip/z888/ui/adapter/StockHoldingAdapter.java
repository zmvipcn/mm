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

public class StockHoldingAdapter extends RecyclerView.Adapter<StockHoldingAdapter.ViewHolder> {
    
    private List<Map<String, Object>> data = new ArrayList<>();
    
    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stock_holding, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);
        
        String stockCode = (String) item.get("stock_code");
        String stockName = (String) item.get("stock_name");
        
        holder.tvStockCode.setText(stockCode);
        holder.tvStockName.setText(stockName);
        
        Object totalSharesObj = item.get("total_shares");
        if (totalSharesObj != null) {
            int totalShares = totalSharesObj instanceof Number ? 
                ((Number) totalSharesObj).intValue() : 
                Integer.parseInt(String.valueOf(totalSharesObj));
            holder.tvShares.setText(String.valueOf(totalShares));
        }
        
        Object avgCostObj = item.get("avg_cost");
        if (avgCostObj != null) {
            double avgCost = avgCostObj instanceof Number ? 
                ((Number) avgCostObj).doubleValue() : 
                Double.parseDouble(String.valueOf(avgCostObj));
            holder.tvAvgCost.setText("¥" + FormatUtils.formatMoney(avgCost));
        }
        
        Object currentPriceObj = item.get("current_price");
        if (currentPriceObj != null) {
            double currentPrice = currentPriceObj instanceof Number ? 
                ((Number) currentPriceObj).doubleValue() : 
                Double.parseDouble(String.valueOf(currentPriceObj));
            holder.tvCurrentPrice.setText("¥" + FormatUtils.formatMoney(currentPrice));
            
            Object profitObj = item.get("profit");
            if (profitObj != null) {
                double profit = profitObj instanceof Number ? 
                    ((Number) profitObj).doubleValue() : 
                    Double.parseDouble(String.valueOf(profitObj));
                
                if (profit > 0) {
                    holder.tvCurrentPrice.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_positive));
                    holder.tvProfit.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_positive));
                    holder.tvProfit.setText("+" + FormatUtils.formatMoney(profit));
                } else if (profit < 0) {
                    holder.tvCurrentPrice.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_negative));
                    holder.tvProfit.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_negative));
                    holder.tvProfit.setText(FormatUtils.formatMoney(profit));
                } else {
                    holder.tvCurrentPrice.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
                    holder.tvProfit.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
                    holder.tvProfit.setText("¥0.00");
                }
            }
        }
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvStockCode;
        TextView tvStockName;
        TextView tvShares;
        TextView tvAvgCost;
        TextView tvCurrentPrice;
        TextView tvProfit;
        
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStockCode = itemView.findViewById(R.id.tvStockCode);
            tvStockName = itemView.findViewById(R.id.tvStockName);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvAvgCost = itemView.findViewById(R.id.tvAvgCost);
            tvCurrentPrice = itemView.findViewById(R.id.tvCurrentPrice);
            tvProfit = itemView.findViewById(R.id.tvProfit);
        }
    }
}
