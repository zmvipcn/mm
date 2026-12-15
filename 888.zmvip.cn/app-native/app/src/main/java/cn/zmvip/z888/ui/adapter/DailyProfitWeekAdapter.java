package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.DailyProfitDay;
import cn.zmvip.z888.model.DailyProfitWeek;
import cn.zmvip.z888.utils.FormatUtils;

public class DailyProfitWeekAdapter extends RecyclerView.Adapter<DailyProfitWeekAdapter.ViewHolder> {

    private List<DailyProfitWeek> data = new ArrayList<>();

    public void setData(List<DailyProfitWeek> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_daily_profit_week, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DailyProfitWeek week = data.get(position);
        List<DailyProfitDay> days = week.getDays();
        
        bindDayView(holder.tvDay1, days != null && days.size() > 0 ? days.get(0) : null);
        bindDayView(holder.tvDay2, days != null && days.size() > 1 ? days.get(1) : null);
        bindDayView(holder.tvDay3, days != null && days.size() > 2 ? days.get(2) : null);
        bindDayView(holder.tvDay4, days != null && days.size() > 3 ? days.get(3) : null);
        bindDayView(holder.tvDay5, days != null && days.size() > 4 ? days.get(4) : null);
        
        double weekProfit = week.getWeekProfit();
        holder.tvWeekProfit.setText(FormatUtils.formatMoneyWithSign(weekProfit));
        holder.tvWeekProfit.setTextColor((int) FormatUtils.getColorByValue(weekProfit));
    }

    private void bindDayView(TextView textView, DailyProfitDay day) {
        if (day == null) {
            textView.setText("-");
            textView.setTextColor(ContextCompat.getColor(textView.getContext(), R.color.text_secondary));
            return;
        }
        
        StringBuilder sb = new StringBuilder();
        sb.append(day.getDay()).append("日\n");
        
        double profit = day.getProfit();
        sb.append(FormatUtils.formatMoneyWithSign(profit));
        
        textView.setText(sb.toString());
        
        int textColor = (int) FormatUtils.getColorByValue(profit);
        textView.setTextColor(textColor);
        
        if (day.isCurrentMonth()) {
            textView.getPaint().setFakeBoldText(true);
        } else {
            textView.getPaint().setFakeBoldText(false);
        }
        
        textView.setTextSize(11);
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDay1;
        TextView tvDay2;
        TextView tvDay3;
        TextView tvDay4;
        TextView tvDay5;
        TextView tvWeekProfit;

        ViewHolder(View itemView) {
            super(itemView);
            tvDay1 = itemView.findViewById(R.id.tvDay1);
            tvDay2 = itemView.findViewById(R.id.tvDay2);
            tvDay3 = itemView.findViewById(R.id.tvDay3);
            tvDay4 = itemView.findViewById(R.id.tvDay4);
            tvDay5 = itemView.findViewById(R.id.tvDay5);
            tvWeekProfit = itemView.findViewById(R.id.tvWeekProfit);
        }
    }
}
