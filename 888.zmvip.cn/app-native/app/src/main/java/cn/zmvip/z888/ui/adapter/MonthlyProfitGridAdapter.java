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
import cn.zmvip.z888.utils.FormatUtils;

public class MonthlyProfitGridAdapter extends RecyclerView.Adapter<MonthlyProfitGridAdapter.ViewHolder> {

    public static class MonthData {
        int month;
        double profit;

        public MonthData(int month, double profit) {
            this.month = month;
            this.profit = profit;
        }
    }

    private List<List<MonthData>> data = new ArrayList<>();

    public void setData(List<List<MonthData>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_monthly_profit_grid, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        List<MonthData> row = data.get(position);
        
        bindMonthView(holder.tvMonth1, row != null && row.size() > 0 ? row.get(0) : null);
        bindMonthView(holder.tvMonth2, row != null && row.size() > 1 ? row.get(1) : null);
        bindMonthView(holder.tvMonth3, row != null && row.size() > 2 ? row.get(2) : null);
        bindMonthView(holder.tvMonth4, row != null && row.size() > 3 ? row.get(3) : null);
    }

    private void bindMonthView(TextView textView, MonthData monthData) {
        if (monthData == null) {
            textView.setText("");
            return;
        }
        
        StringBuilder sb = new StringBuilder();
        sb.append(monthData.month).append("月\n");
        sb.append(FormatUtils.formatMoneyWithSign(monthData.profit));
        
        textView.setText(sb.toString());
        textView.setTextColor((int) FormatUtils.getColorByValue(monthData.profit));
        
        if (monthData.profit != 0) {
            textView.getPaint().setFakeBoldText(true);
        } else {
            textView.getPaint().setFakeBoldText(false);
        }
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMonth1;
        TextView tvMonth2;
        TextView tvMonth3;
        TextView tvMonth4;

        ViewHolder(View itemView) {
            super(itemView);
            tvMonth1 = itemView.findViewById(R.id.tvMonth1);
            tvMonth2 = itemView.findViewById(R.id.tvMonth2);
            tvMonth3 = itemView.findViewById(R.id.tvMonth3);
            tvMonth4 = itemView.findViewById(R.id.tvMonth4);
        }
    }
}
