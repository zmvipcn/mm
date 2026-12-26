package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class TTradingPlan implements Serializable {
    @SerializedName("id")
    public long id;
    @SerializedName("stock_code")
    public String stockCode = "";
    @SerializedName("stock_name")
    public String stockName = "";
    @SerializedName("start_date")
    public String startDate = "";
    @SerializedName("ratio")
    public double ratio;
    @SerializedName("base_price")
    public double basePrice;
    @SerializedName("suggest_mode")
    public String suggestMode = "direction";
    @SerializedName("current_price")
    public double currentPrice;
    @SerializedName("buy_qty")
    public int buyQty = 100;
    @SerializedName("sell_qty")
    public int sellQty = 100;
    @SerializedName("fee_rate")
    public double feeRate;
    @SerializedName("fee_rate_unit")
    public String feeRateUnit = "percent";
    @SerializedName("min_fee")
    public double minFee = 5;
    @SerializedName("stamp_duty_rate")
    public double stampDutyRate = 0.05;
    @SerializedName("transfer_fee_rate")
    public double transferFeeRate = 0.001;
    @SerializedName("note")
    public String note = "";
    @SerializedName("status")
    public int status = 1;
    @SerializedName("last_trade_side")
    public String lastTradeSide = "";
    @SerializedName("last_trade_price")
    public double lastTradePrice;
    @SerializedName("last_trade_date")
    public String lastTradeDate = "";
    @SerializedName("last_trade_qty")
    public int lastTradeQty;
    @SerializedName("position_qty")
    public int positionQty;
    @SerializedName("avg_cost")
    public double avgCost;
    @SerializedName("realized_profit")
    public double realizedProfit;
    @SerializedName("unrealized_profit")
    public double unrealizedProfit;
    @SerializedName("total_profit")
    public double totalProfit;
    @SerializedName("suggest_buy")
    public double suggestBuy;
    @SerializedName("suggest_sell")
    public double suggestSell;
    @SerializedName("next_side")
    public String nextSide = "";
    @SerializedName("next_price")
    public double nextPrice;
}
