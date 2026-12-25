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
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.utils.FormatUtils;

public class AssetRecordsAdapter extends RecyclerView.Adapter<AssetRecordsAdapter.ViewHolder> {

    private List<DailyAsset> data = new ArrayList<>();
    private OnItemLongClickListener onItemLongClickListener;

    public interface OnItemLongClickListener {
        void onItemLongClick(DailyAsset asset, int position);
    }

    public void setOnItemLongClickListener(OnItemLongClickListener listener) {
        this.onItemLongClickListener = listener;
    }

    public void setData(List<DailyAsset> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_asset_record_detail, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DailyAsset item = data.get(position);
        holder.tvDate.setText(item.getAssetDate());
        holder.tvTotalAsset.setText("总资产 ¥" + FormatUtils.formatMoney(item.getTotalAsset()));

        if (item.getCash() > 0.0001) {
            holder.tvCash.setText("可用资金 ¥" + FormatUtils.formatMoney(item.getCash()));
        } else {
            holder.tvCash.setText("可用资金 -");
        }

        Double calculatedDailyProfit = item.getCalculatedDailyProfit();
        double dailyProfit = calculatedDailyProfit != null ? calculatedDailyProfit : item.getDailyProfit();
        holder.tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
        holder.tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));

        Double calculatedDailyRate = item.getCalculatedDailyRate();
        double dailyRate = calculatedDailyRate != null ? calculatedDailyRate : item.getDailyRate();
        holder.tvDailyRate.setText("日收益率 " + FormatUtils.formatPercentWithSign(dailyRate));
        holder.tvDailyRate.setTextColor((int) FormatUtils.getColorByValue(dailyRate));

        holder.tvNetValue.setText(String.format(java.util.Locale.getDefault(), "净值 %.5f", item.getNetValue()));

        holder.itemView.setOnLongClickListener(v -> {
            if (onItemLongClickListener != null) {
                onItemLongClickListener.onItemLongClick(item, position);
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate;
        TextView tvDailyProfit;
        TextView tvTotalAsset;
        TextView tvCash;
        TextView tvDailyRate;
        TextView tvNetValue;

        ViewHolder(View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvDailyProfit = itemView.findViewById(R.id.tvDailyProfit);
            tvTotalAsset = itemView.findViewById(R.id.tvTotalAsset);
            tvCash = itemView.findViewById(R.id.tvCash);
            tvDailyRate = itemView.findViewById(R.id.tvDailyRate);
            tvNetValue = itemView.findViewById(R.id.tvNetValue);
        }
    }
}
