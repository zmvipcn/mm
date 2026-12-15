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
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.utils.FormatUtils;

public class FundAdapter extends RecyclerView.Adapter<FundAdapter.ViewHolder> {
    
    private List<FundRecord> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(FundRecord record);
    }
    
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    public void setData(List<FundRecord> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_fund, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FundRecord item = data.get(position);

        // 第一排左：产品名称 - 使用完整的 product_id
        if (item.getProductId() != null && !item.getProductId().isEmpty()) {
            holder.tvProductName.setText(item.getProductId());
        } else {
            holder.tvProductName.setText("");
        }
        
        // 第一排中：投资用户，用户名+（ID）
        String displayName = item.getDisplayName();
        String nameWithId = displayName + "（" + item.getManagerId() + "）";
        holder.tvName.setText(nameWithId);
        
        // 第一排右：总资产
        holder.tvTotalAsset.setText("¥" + FormatUtils.formatMoney(item.getTotalAsset()));
        
        // 第三排左：本金
        holder.tvPrincipal.setText("¥" + FormatUtils.formatMoney(item.getPrincipal()));
        
        // 第三排中：份额
        holder.tvShares.setText(FormatUtils.formatShares(item.getShares()) + "份");

        // 第三排右：盈亏
        double profit = item.getProfit();
        holder.tvProfit.setText(FormatUtils.formatMoneyWithSign(profit));
        holder.tvProfit.setTextColor((int) FormatUtils.getColorByValue(profit));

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
        TextView tvProductName;
        TextView tvTotalAsset;
        TextView tvPrincipal;
        TextView tvShares;
        TextView tvProfit;

        ViewHolder(View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvProductName = itemView.findViewById(R.id.tvProductName);
            tvTotalAsset = itemView.findViewById(R.id.tvTotalAsset);
            tvPrincipal = itemView.findViewById(R.id.tvPrincipal);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvProfit = itemView.findViewById(R.id.tvProfit);
        }
    }
}
