package cn.zmvip.z888.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cn.zmvip.z888.R;
import cn.zmvip.z888.utils.FormatUtils;

public class PersonalInvestAdapter extends RecyclerView.Adapter<PersonalInvestAdapter.ViewHolder> {

    private List<Map<String, Object>> data = new ArrayList<>();

    public void setData(List<Map<String, Object>> data) {
        this.data = data != null ? data : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_personal_invest, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = data.get(position);

        String investDate = (String) item.get("invest_date");
        holder.tvInvestDate.setText(investDate != null ? investDate : "");

        String investType = (String) item.get("invest_type");
        if ("deposit".equals(investType)) {
            holder.tvInvestType.setText("存入");
            holder.tvInvestType.setBackgroundResource(R.drawable.badge_success);
        } else {
            holder.tvInvestType.setText("取出");
            holder.tvInvestType.setBackgroundResource(R.drawable.badge_danger);
        }

        Object amountObj = item.get("amount");
        double amount = 0;
        if (amountObj instanceof Number) {
            amount = ((Number) amountObj).doubleValue();
        }
        holder.tvInvestAmount.setText("¥" + FormatUtils.formatMoney(amount));

        String notes = (String) item.get("notes");
        if (notes != null && !notes.isEmpty()) {
            holder.tvInvestNotes.setText(notes);
            holder.tvInvestNotes.setVisibility(View.VISIBLE);
        } else {
            holder.tvInvestNotes.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvInvestDate;
        TextView tvInvestType;
        TextView tvInvestAmount;
        TextView tvInvestNotes;

        ViewHolder(View itemView) {
            super(itemView);
            tvInvestDate = itemView.findViewById(R.id.tvInvestDate);
            tvInvestType = itemView.findViewById(R.id.tvInvestType);
            tvInvestAmount = itemView.findViewById(R.id.tvInvestAmount);
            tvInvestNotes = itemView.findViewById(R.id.tvInvestNotes);
        }
    }
}
