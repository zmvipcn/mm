package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

public class TTradingPlansResult {
    @SerializedName("plans")
    public List<TTradingPlan> plans = new ArrayList<>();
    @SerializedName("total")
    public int total;
}
