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

public class StockTransactionAdapter extends RecyclerView.Adapter<StockTransactionAdapter.ViewHolder> {
    
    private List<Map<String, Object>> data = new ArrayList<>();
    
    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stock_transaction, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);
        
        String tradeDate = (String) item.get("trade_date");
        holder.tvTradeDate.setText(tradeDate);
        
        String stockCode = (String) item.get("stock_code");
        holder.tvStockCode.setText(stockCode);
        
        String stockName = (String) item.get("stock_name");
        holder.tvStockName.setText(stockName);
        
        String tradeType = (String) item.get("trade_type");
        if ("buy".equals(tradeType)) {
            holder.tvTradeType.setText("买入");
            holder.tvTradeType.setBackgroundColor(holder.itemView.getContext().getResources().getColor(R.color.profit_negative));
        } else if ("dividend".equals(tradeType)) {
            holder.tvTradeType.setText("股息红利");
            holder.tvTradeType.setBackgroundColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
        } else if ("bonus".equals(tradeType)) {
            holder.tvTradeType.setText("送转股");
            holder.tvTradeType.setBackgroundColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
        } else {
            holder.tvTradeType.setText("卖出");
            holder.tvTradeType.setBackgroundColor(holder.itemView.getContext().getResources().getColor(R.color.profit_positive));
        }
        
        Object tradePriceObj = item.get("trade_price");
        if (tradePriceObj != null) {
            double tradePrice = tradePriceObj instanceof Number ? 
                ((Number) tradePriceObj).doubleValue() : 
                Double.parseDouble(String.valueOf(tradePriceObj));
            holder.tvTradePrice.setText("¥" + FormatUtils.formatMoney(tradePrice));
        }
        
        Object sharesObj = item.get("shares");
        if (sharesObj != null) {
            int shares = sharesObj instanceof Number ? 
                ((Number) sharesObj).intValue() : 
                Integer.parseInt(String.valueOf(sharesObj));
            holder.tvShares.setText(String.valueOf(shares));
        }
        
        Object totalAmountObj = item.get("total_amount");
        if (totalAmountObj != null) {
            double totalAmount = totalAmountObj instanceof Number ? 
                ((Number) totalAmountObj).doubleValue() : 
                Double.parseDouble(String.valueOf(totalAmountObj));
            holder.tvTotalAmount.setText("¥" + FormatUtils.formatMoney(totalAmount));
        }
        
        Object commissionObj = item.get("commission");
        if (commissionObj != null) {
            double commission = commissionObj instanceof Number ? 
                ((Number) commissionObj).doubleValue() : 
                Double.parseDouble(String.valueOf(commissionObj));
            holder.tvCommission.setText("¥" + FormatUtils.formatMoney(commission));
        }
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTradeDate;
        TextView tvStockCode;
        TextView tvStockName;
        TextView tvTradeType;
        TextView tvTradePrice;
        TextView tvShares;
        TextView tvTotalAmount;
        TextView tvCommission;
        
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTradeDate = itemView.findViewById(R.id.tvTradeDate);
            tvStockCode = itemView.findViewById(R.id.tvStockCode);
            tvStockName = itemView.findViewById(R.id.tvStockName);
            tvTradeType = itemView.findViewById(R.id.tvTradeType);
            tvTradePrice = itemView.findViewById(R.id.tvTradePrice);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvTotalAmount = itemView.findViewById(R.id.tvTotalAmount);
            tvCommission = itemView.findViewById(R.id.tvCommission);
        }
    }
}
