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
import cn.zmvip.z888.model.Product;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {
    
    private List<Product> data = new ArrayList<>();
    private OnItemClickListener onItemClickListener;
    
    public interface OnItemClickListener {
        void onItemClick(Product product);
    }
    
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }
    
    public void setData(List<Product> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }
    
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_product, parent, false);
        return new ViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Product item = data.get(position);
        
        holder.tvIndex.setText(String.valueOf(position + 1));
        holder.tvName.setText(item.getDisplayName() != null && !item.getDisplayName().isEmpty() 
            ? item.getDisplayName() 
            : item.getName());
        
        if (item.getUserStatus() == 1) {
            holder.tvStatus.setText("启用");
            holder.tvStatus.setBackgroundResource(R.color.primary);
        } else {
            holder.tvStatus.setText("禁用");
            holder.tvStatus.setBackgroundResource(R.color.text_secondary);
        }
        
        holder.tvType.setText(item.getProductType());
        holder.tvDividendMethod.setText(item.getDividendMethod() != null ? item.getDividendMethod() : "");
        if (item.getProductType() != null && item.getProductType().equals("B")) {
            // B类型产品显示费率，不添加%
            holder.tvRatio.setText(String.format("%.2f", item.getDividendRatio()));
        } else {
            // A类型产品显示比例
            holder.tvRatio.setText(String.format("%.2f%%", item.getDividendRatio()));
        }
        holder.tvRemark.setText(item.getRemark() != null ? item.getRemark() : "");
        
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
        TextView tvIndex;
        TextView tvName;
        TextView tvStatus;
        TextView tvType;
        TextView tvDividendMethod;
        TextView tvRatio;
        TextView tvRemark;
        
        ViewHolder(View itemView) {
            super(itemView);
            tvIndex = itemView.findViewById(R.id.tvIndex);
            tvName = itemView.findViewById(R.id.tvName);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvType = itemView.findViewById(R.id.tvType);
            tvDividendMethod = itemView.findViewById(R.id.tvDividendMethod);
            tvRatio = itemView.findViewById(R.id.tvRatio);
            tvRemark = itemView.findViewById(R.id.tvRemark);
        }
    }
}
