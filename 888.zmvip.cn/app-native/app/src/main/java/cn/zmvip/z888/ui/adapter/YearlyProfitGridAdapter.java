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

public class YearlyProfitGridAdapter extends RecyclerView.Adapter<YearlyProfitGridAdapter.ViewHolder> {

    public static class YearData {
        String year;
        double profit;

        public YearData(String year, double profit) {
            this.year = year;
            this.profit = profit;
        }
    }

    private List<List<YearData>> data = new ArrayList<>();

    public void setData(List<List<YearData>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_yearly_profit_grid, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        List<YearData> row = data.get(position);

        bindYearView(holder.tvYear1, row != null && row.size() > 0 ? row.get(0) : null);
        bindYearView(holder.tvYear2, row != null && row.size() > 1 ? row.get(1) : null);
        bindYearView(holder.tvYear3, row != null && row.size() > 2 ? row.get(2) : null);
        bindYearView(holder.tvYear4, row != null && row.size() > 3 ? row.get(3) : null);
    }

    private void bindYearView(TextView textView, YearData yearData) {
        if (yearData == null) {
            textView.setText("");
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append(yearData.year).append("年\n");
        sb.append(FormatUtils.formatMoneyWithSign(yearData.profit));

        textView.setText(sb.toString());
        textView.setTextColor((int) FormatUtils.getColorByValue(yearData.profit));

        if (yearData.profit != 0) {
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
        TextView tvYear1;
        TextView tvYear2;
        TextView tvYear3;
        TextView tvYear4;

        ViewHolder(View itemView) {
            super(itemView);
            tvYear1 = itemView.findViewById(R.id.tvYear1);
            tvYear2 = itemView.findViewById(R.id.tvYear2);
            tvYear3 = itemView.findViewById(R.id.tvYear3);
            tvYear4 = itemView.findViewById(R.id.tvYear4);
        }
    }
}
