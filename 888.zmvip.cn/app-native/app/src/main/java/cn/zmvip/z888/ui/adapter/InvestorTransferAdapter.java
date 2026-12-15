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

public class InvestorTransferAdapter extends RecyclerView.Adapter<InvestorTransferAdapter.ViewHolder> {
    
    private List<Map<String, Object>> data = new ArrayList<>();
    private Map<String, Object> transferSharesCalc = new java.util.HashMap<>();
    
    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    public void setTransferSharesCalc(Map<String, Object> transferSharesCalc) {
        this.transferSharesCalc = transferSharesCalc != null ? transferSharesCalc : new java.util.HashMap<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_investor_transfer, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);
        
        holder.tvDate.setText(getString(item, "transfer_date"));
        
        String transferType = getString(item, "transfer_type");
        boolean isIn = "in".equals(transferType);
        holder.tvType.setText(isIn ? "买入" : "赎回");
        holder.tvType.setBackgroundResource(isIn ? R.color.green : R.color.orange);
        
        double amount = getDouble(item, "amount");
        holder.tvAmount.setText((isIn ? "+" : "-") + "¥" + FormatUtils.formatMoney(amount));
        holder.tvAmount.setTextColor(isIn ? Color.parseColor("#4CAF50") : Color.parseColor("#FF5722"));
        
        Object idObj = item.get("id");
        if (idObj != null && transferSharesCalc.containsKey(idObj.toString())) {
            Object calcObj = transferSharesCalc.get(idObj.toString());
            if (calcObj instanceof Map) {
                Map<String, Object> calc = (Map<String, Object>) calcObj;
                double shares = getDouble(calc, "shares");
                double remainingShares = getDouble(calc, "remaining_shares");
                double netValue = getDouble(calc, "net_value");
                
                holder.tvShares.setText(FormatUtils.formatShares(shares) + "份");
                holder.tvRemainingShares.setText(FormatUtils.formatShares(remainingShares) + "份");
                holder.tvPrice.setText(String.format("%.5f", netValue));
            }
        } else {
            double shares = getDouble(item, "shares");
            double pricePerShare = getDouble(item, "price_per_share");
            
            holder.tvShares.setText(FormatUtils.formatShares(shares) + "份");
            holder.tvRemainingShares.setText("-");
            holder.tvPrice.setText(String.format("%.5f", pricePerShare));
        }
        
        Object confirmedObj = item.get("confirmed");
        boolean confirmed = confirmedObj != null && ((Number) confirmedObj).intValue() == 1;
        holder.tvStatus.setText(confirmed ? "已确认" : "待确认");
        holder.tvStatus.setBackgroundResource(confirmed ? R.color.green : R.color.orange);
        
        String notes = getString(item, "notes");
        holder.tvNotes.setText(notes != null && !notes.isEmpty() ? notes : "-");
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
        if (obj instanceof String) {
            try {
                return Double.parseDouble((String) obj);
            } catch (Exception e) {
                return 0;
            }
        }
        return 0;
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate;
        TextView tvType;
        TextView tvAmount;
        TextView tvShares;
        TextView tvRemainingShares;
        TextView tvPrice;
        TextView tvStatus;
        TextView tvNotes;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvType = itemView.findViewById(R.id.tvType);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvRemainingShares = itemView.findViewById(R.id.tvRemainingShares);
            tvPrice = itemView.findViewById(R.id.tvPrice);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvNotes = itemView.findViewById(R.id.tvNotes);
        }
    }
}
