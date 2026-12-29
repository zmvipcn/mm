package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class OperationLog {
    @SerializedName("id")
    public long id;
    @SerializedName("action")
    public String action = "";
    @SerializedName("detail")
    public String detail = "";
    @SerializedName("method")
    public String method = "";
    @SerializedName("path")
    public String path = "";
    @SerializedName("created_at")
    public String createdAt = "";
}
