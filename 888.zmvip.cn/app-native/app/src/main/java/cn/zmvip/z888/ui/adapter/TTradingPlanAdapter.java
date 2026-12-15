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
import java.util.Locale;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.TTradingPlan;

public class TTradingPlanAdapter extends RecyclerView.Adapter<TTradingPlanAdapter.ViewHolder> {

    public interface Listener {
        void onBuy(TTradingPlan plan);

        void onSell(TTradingPlan plan);

        void onHistory(TTradingPlan plan);

        void onEdit(TTradingPlan plan);

        void onDelete(TTradingPlan plan);
    }

    private final List<TTradingPlan> data = new ArrayList<>();
    private Listener listener;

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<TTradingPlan> plans) {
        data.clear();
        if (plans != null) {
            data.addAll(plans);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_t_trading_plan, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TTradingPlan plan = data.get(position);
        String title = plan.stockName == null || plan.stockName.isEmpty() ? plan.stockCode : plan.stockName;
        if (title == null || title.isEmpty()) {
            title = "未命名计划";
        }
        holder.tvStock.setText(title);
        holder.tvStatus.setText(plan.status == 0 ? "已结束" : "进行中");
        String mode = "grid".equals(plan.suggestMode) ? "固定价网格" : "方向模式";
        holder.tvSub.setText(String.format(Locale.CHINA, "%s · 开始 %s · 比例 %s%% · %s",
                plan.stockCode == null ? "" : plan.stockCode, plan.startDate, trim(plan.ratio), mode));
        holder.tvSummary.setText(String.format(Locale.CHINA, "当前价 ¥%s · 持仓 %d 股 · 成本 ¥%s",
                trim(plan.currentPrice), plan.positionQty, trim(plan.avgCost)));
        String side = "buy".equals(plan.nextSide) ? "买入" : "sell".equals(plan.nextSide) ? "卖出" : "—";
        StringBuilder suggest = new StringBuilder(String.format(Locale.CHINA, "下次建议：%s ¥%s", side, trim(plan.nextPrice)));
        if (plan.suggestBuy > 0 && !"buy".equals(plan.nextSide)) {
            suggest.append(" · 买 ¥").append(trim(plan.suggestBuy));
        }
        if (plan.suggestSell > 0 && !"sell".equals(plan.nextSide)) {
            suggest.append(" · 卖 ¥").append(trim(plan.suggestSell));
        }
        if (plan.lastTradeDate != null && !plan.lastTradeDate.isEmpty()) {
            suggest.append(" · 最近 ").append(plan.lastTradeDate).append(" ¥").append(trim(plan.lastTradePrice));
        }
        holder.tvSuggest.setText(suggest.toString());
        holder.tvProfit.setText(String.format(Locale.CHINA, "已实现 ¥%s · 浮动 ¥%s · 合计 ¥%s",
                trim(plan.realizedProfit), trim(plan.unrealizedProfit), trim(plan.totalProfit)));
        holder.tvProfit.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), profitColor(plan.totalProfit)));

        holder.btnBuy.setOnClickListener(v -> {
            if (listener != null) listener.onBuy(plan);
        });
        holder.btnSell.setOnClickListener(v -> {
            if (listener != null) listener.onSell(plan);
        });
        holder.btnHistory.setOnClickListener(v -> {
            if (listener != null) listener.onHistory(plan);
        });
        holder.btnEdit.setOnClickListener(v -> {
            if (listener != null) listener.onEdit(plan);
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onDelete(plan);
        });
    }

    private static int profitColor(double value) {
        if (value > 0) return R.color.profit_positive;
        if (value < 0) return R.color.profit_negative;
        return R.color.profit_zero;
    }

    private static String trim(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.000001) {
            return String.format(Locale.CHINA, "%.0f", value);
        }
        return String.format(Locale.CHINA, "%.2f", value);
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvStock;
        final TextView tvStatus;
        final TextView tvSub;
        final TextView tvSummary;
        final TextView tvSuggest;
        final TextView tvProfit;
        final TextView btnBuy;
        final TextView btnSell;
        final TextView btnHistory;
        final TextView btnEdit;
        final TextView btnDelete;

        ViewHolder(View itemView) {
            super(itemView);
            tvStock = itemView.findViewById(R.id.tvPlanStock);
            tvStatus = itemView.findViewById(R.id.tvPlanStatus);
            tvSub = itemView.findViewById(R.id.tvPlanSub);
            tvSummary = itemView.findViewById(R.id.tvPlanSummary);
            tvSuggest = itemView.findViewById(R.id.tvPlanSuggest);
            tvProfit = itemView.findViewById(R.id.tvPlanProfit);
            btnBuy = itemView.findViewById(R.id.btnPlanBuy);
            btnSell = itemView.findViewById(R.id.btnPlanSell);
            btnHistory = itemView.findViewById(R.id.btnPlanHistory);
            btnEdit = itemView.findViewById(R.id.btnPlanEdit);
            btnDelete = itemView.findViewById(R.id.btnPlanDelete);
        }
    }
}
