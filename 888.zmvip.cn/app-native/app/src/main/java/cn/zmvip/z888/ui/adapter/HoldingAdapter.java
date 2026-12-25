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
import cn.zmvip.z888.model.Holding;
import cn.zmvip.z888.utils.FormatUtils;

public class HoldingAdapter extends RecyclerView.Adapter<HoldingAdapter.ViewHolder> {
    
    private List<Holding> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;

    public interface OnItemClickListener {
        void onItemClick(Holding holding);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    public void setData(List<Holding> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_holding, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Holding item = data.get(position);
        
        holder.tvStockName.setText(item.getStockName());
        boolean fromT = item.getSource() != null && item.getSource().contains("做T");
        holder.tvStockCode.setText(item.getStockCode());
        if (holder.tvTTag != null) {
            holder.tvTTag.setVisibility(fromT ? android.view.View.VISIBLE : android.view.View.GONE);
        }
        holder.tvShares.setText(item.getShares() + "股");
        holder.tvCostPrice.setText("¥" + FormatUtils.formatMoney(item.getCostPrice()));
        holder.tvCurrentPrice.setText("¥" + FormatUtils.formatMoney(item.getCurrentPrice()));
        holder.tvMarketValue.setText("¥" + FormatUtils.formatMoney(item.getMarketValue()));
        
        double profit = item.getProfit();
        String profitText = (profit >= 0 ? "+" : "") + FormatUtils.formatMoney(profit);
        String profitRatioText = " (" + (item.getProfitRatio() >= 0 ? "+" : "") + 
            FormatUtils.formatPercent(item.getProfitRatio()) + ")";
        holder.tvProfit.setText(profitText + profitRatioText);
        
        int profitColor = profit >= 0 ? 0xFFE53935 : 0xFF43A047;
        holder.tvProfit.setTextColor(profitColor);
        holder.tvMarketValue.setTextColor(profitColor);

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
        TextView tvStockName;
        TextView tvTTag;
        TextView tvStockCode;
        TextView tvShares;
        TextView tvCostPrice;
        TextView tvCurrentPrice;
        TextView tvMarketValue;
        TextView tvProfit;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvStockName = itemView.findViewById(R.id.tvStockName);
            tvTTag = itemView.findViewById(R.id.tvTTag);
            tvStockCode = itemView.findViewById(R.id.tvStockCode);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvCostPrice = itemView.findViewById(R.id.tvCostPrice);
            tvCurrentPrice = itemView.findViewById(R.id.tvCurrentPrice);
            tvMarketValue = itemView.findViewById(R.id.tvMarketValue);
            tvProfit = itemView.findViewById(R.id.tvProfit);
        }
    }
}
