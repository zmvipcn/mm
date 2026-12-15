package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class StockQuote {
    @SerializedName("code")
    public String code = "";
    @SerializedName("name")
    public String name = "";
    @SerializedName("current_price")
    public double currentPrice;
    @SerializedName("prev_close")
    public double prevClose;
    @SerializedName("change_percent")
    public double changePercent;
}
