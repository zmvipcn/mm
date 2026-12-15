package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class TTradingTrade implements Serializable {
    @SerializedName("id")
    public long id;
    @SerializedName("plan_id")
    public long planId;
    @SerializedName("trade_date")
    public String tradeDate = "";
    @SerializedName("side")
    public String side = "buy";
    @SerializedName("price")
    public double price;
    @SerializedName("qty")
    public int qty;
    @SerializedName("fee")
    public double fee;
    @SerializedName("realized_profit")
    public double realizedProfit;
    @SerializedName("note")
    public String note = "";
}
