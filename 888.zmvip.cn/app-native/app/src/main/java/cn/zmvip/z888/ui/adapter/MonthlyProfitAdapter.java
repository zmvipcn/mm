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
import cn.zmvip.z888.model.MonthlyProfitItem;
import cn.zmvip.z888.utils.FormatUtils;

public class MonthlyProfitAdapter extends RecyclerView.Adapter<MonthlyProfitAdapter.ViewHolder> {

    private List<MonthlyProfitItem> data = new ArrayList<>();

    public void setData(List<MonthlyProfitItem> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_monthly_profit, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MonthlyProfitItem item = data.get(position);
        
        String title = item.getYear() + "年" + item.getMonth() + "月";
        holder.tvMonthTitle.setText(title);
        holder.tvMonthDays.setText(item.getDays() + "天数据");
        
        double profit = item.getProfit();
        holder.tvMonthProfit.setText(FormatUtils.formatMoneyWithSign(profit));
        holder.tvMonthProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMonthTitle;
        TextView tvMonthDays;
        TextView tvMonthProfit;

        ViewHolder(View itemView) {
            super(itemView);
            tvMonthTitle = itemView.findViewById(R.id.tvMonthTitle);
            tvMonthDays = itemView.findViewById(R.id.tvMonthDays);
            tvMonthProfit = itemView.findViewById(R.id.tvMonthProfit);
        }
    }
}
