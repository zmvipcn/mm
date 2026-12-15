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
import cn.zmvip.z888.model.YearlyProfitItem;
import cn.zmvip.z888.utils.FormatUtils;

public class YearlyProfitAdapter extends RecyclerView.Adapter<YearlyProfitAdapter.ViewHolder> {

    private List<YearlyProfitItem> data = new ArrayList<>();

    public void setData(List<YearlyProfitItem> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_yearly_profit, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        YearlyProfitItem item = data.get(position);
        
        holder.tvYearTitle.setText(item.getYear() + "年");
        
        double profit = item.getProfit();
        holder.tvYearProfit.setText(FormatUtils.formatMoneyWithSign(profit));
        holder.tvYearProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
        
        if (profit != 0) {
            holder.tvYearProfit.getPaint().setFakeBoldText(true);
        } else {
            holder.tvYearProfit.getPaint().setFakeBoldText(false);
        }
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvYearTitle;
        TextView tvYearProfit;

        ViewHolder(View itemView) {
            super(itemView);
            tvYearTitle = itemView.findViewById(R.id.tvYearTitle);
            tvYearProfit = itemView.findViewById(R.id.tvYearProfit);
        }
    }
}
