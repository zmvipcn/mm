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

public class StockWatchlistAdapter extends RecyclerView.Adapter<StockWatchlistAdapter.ViewHolder> {
    
    private List<Map<String, Object>> data = new ArrayList<>();
    
    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stock_watchlist, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);
        
        String stockCode = (String) item.get("stock_code");
        String stockName = (String) item.get("stock_name");
        
        holder.tvStockCode.setText(stockCode);
        holder.tvStockName.setText(stockName);
        
        Object currentPriceObj = item.get("current_price");
        if (currentPriceObj != null) {
            double currentPrice = currentPriceObj instanceof Number ? 
                ((Number) currentPriceObj).doubleValue() : 
                Double.parseDouble(String.valueOf(currentPriceObj));
            holder.tvCurrentPrice.setText(FormatUtils.formatMoney(currentPrice));
            
            Object changePercentObj = item.get("change_percent");
            if (changePercentObj != null) {
                double changePercent = changePercentObj instanceof Number ? 
                    ((Number) changePercentObj).doubleValue() : 
                    Double.parseDouble(String.valueOf(changePercentObj));
                
                if (changePercent > 0) {
                    holder.tvCurrentPrice.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_positive));
                    holder.tvChangePercent.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_positive));
                    holder.tvChangePercent.setText("+" + FormatUtils.formatPercent(changePercent));
                } else if (changePercent < 0) {
                    holder.tvCurrentPrice.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_negative));
                    holder.tvChangePercent.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.profit_negative));
                    holder.tvChangePercent.setText(FormatUtils.formatPercent(changePercent));
                } else {
                    holder.tvCurrentPrice.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
                    holder.tvChangePercent.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
                    holder.tvChangePercent.setText("0.00%");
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
        TextView tvCurrentPrice;
        TextView tvChangePercent;
        
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStockCode = itemView.findViewById(R.id.tvStockCode);
            tvStockName = itemView.findViewById(R.id.tvStockName);
            tvCurrentPrice = itemView.findViewById(R.id.tvCurrentPrice);
            tvChangePercent = itemView.findViewById(R.id.tvChangePercent);
        }
    }
}
