package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

public class TTradingPlanDetail {
    @SerializedName("plan")
    public TTradingPlan plan;
    @SerializedName("trades")
    public List<TTradingTrade> trades = new ArrayList<>();
}
