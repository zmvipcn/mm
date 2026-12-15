package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class StockSuggestion {
    @SerializedName("code")
    public String code = "";
    @SerializedName("name")
    public String name = "";
    @SerializedName("market")
    public String market = "";

    @Override
    public String toString() {
        return name + " " + code;
    }
}
