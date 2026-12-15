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
import cn.zmvip.z888.model.PersonalInvestTransfer;
import cn.zmvip.z888.utils.FormatUtils;

public class PersonalInvestTransferAdapter extends RecyclerView.Adapter<PersonalInvestTransferAdapter.ViewHolder> {
    
    private List<PersonalInvestTransfer> data = new ArrayList<>();
    
    public void setData(List<PersonalInvestTransfer> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transfer, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PersonalInvestTransfer item = data.get(position);
        
        // 显示日期
        holder.tvDate.setText(FormatUtils.formatDate(item.getTransferDate()));
        
        // 显示产品名称
        if (item.getProductName() != null && !item.getProductName().isEmpty()) {
            holder.tvProductId.setText(item.getProductName());
        } else if (item.getProductId() != null && !item.getProductId().isEmpty()) {
            holder.tvProductId.setText(item.getProductId());
        } else {
            holder.tvProductId.setText("");
        }
        
        // 正确处理transferType
        String typeToCheck = item.getDisplayType();
        if (typeToCheck == null || typeToCheck.isEmpty()) {
            typeToCheck = item.getTransferType();
        }
        
        // 设置类型和颜色
        boolean isBuy = "in".equals(typeToCheck) || "买入".equals(typeToCheck);
        String transferType = isBuy ? "买入" : "赎回";
        holder.tvType.setText(transferType);
        holder.tvType.setBackgroundResource(isBuy ? R.color.green : R.color.orange);
        
        // 设置金额
        holder.tvAmount.setText("¥" + FormatUtils.formatMoney(item.getAmount()));
        
        // 设置单价 - 保留5位小数
        double pricePerShare = item.getPricePerShare();
        if (pricePerShare > 0) {
            holder.tvPricePerShare.setText(String.format("%.5f", pricePerShare));
        } else {
            holder.tvPricePerShare.setText("1.00000");
        }
        
        // 显示基金经理（fromName是基金经理）
        String managerName = item.getFromName() != null ? item.getFromName() : "";
        holder.tvManager.setText(managerName);
        
        // 设置份额
        holder.tvShares.setText(FormatUtils.formatShares(item.getShares()) + "份");
        
        // 设置剩余份额
        double remainingShares = item.getRemainingShares();
        if (remainingShares > 0) {
            holder.tvRemainingShares.setText(FormatUtils.formatShares(remainingShares) + "份");
        } else {
            holder.tvRemainingShares.setText("0份");
        }
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate;
        TextView tvProductId;
        TextView tvType;
        TextView tvAmount;
        TextView tvPricePerShare;
        TextView tvManager;
        TextView tvShares;
        TextView tvRemainingShares;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvProductId = itemView.findViewById(R.id.tvProductId);
            tvType = itemView.findViewById(R.id.tvType);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvPricePerShare = itemView.findViewById(R.id.tvPricePerShare);
            tvManager = itemView.findViewById(R.id.tvManager);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvRemainingShares = itemView.findViewById(R.id.tvRemainingShares);
        }
    }
}
