package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Investor;
import cn.zmvip.z888.utils.FormatUtils;

public class InvestorAdapter extends RecyclerView.Adapter<InvestorAdapter.ViewHolder> {
    
    private List<Investor> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    private OnEditClickListener onEditClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(Investor investor);
    }
    
    public interface OnEditClickListener {
        void onEditClick(Investor investor);
    }
    
    public void setData(List<Investor> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    public void setOnEditClickListener(OnEditClickListener listener) {
        this.onEditClickListener = listener;
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_investor, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Investor item = data.get(position);
        
        holder.tvName.setText(item.getDisplayName());
        holder.tvStatus.setText(item.isActive() ? "活跃" : "暂停");
        holder.tvPrincipal.setText("¥" + FormatUtils.formatMoney(item.getPrincipal()));
        holder.tvShares.setText(FormatUtils.formatShares(item.getTotalShares()) + "份");
        
        double profit = item.getProfit();
        holder.tvProfit.setText(FormatUtils.formatMoneyWithSign(profit));
        holder.tvProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
        
        holder.itemView.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onItemClick(item);
            }
        });
        
        holder.btnEdit.setOnClickListener(v -> {
            if (onEditClickListener != null) {
                onEditClickListener.onEditClick(item);
            }
        });
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        TextView tvStatus;
        TextView tvPrincipal;
        TextView tvShares;
        TextView tvProfit;
        MaterialButton btnEdit;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvPrincipal = itemView.findViewById(R.id.tvPrincipal);
            tvShares = itemView.findViewById(R.id.tvShares);
            tvProfit = itemView.findViewById(R.id.tvProfit);
            btnEdit = itemView.findViewById(R.id.btnEdit);
        }
    }
}
