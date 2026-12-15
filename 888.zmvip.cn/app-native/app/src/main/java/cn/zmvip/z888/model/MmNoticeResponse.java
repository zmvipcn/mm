package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

public class MmNoticeResponse {
    private List<MmNotice> list;
    @SerializedName("last_id")
    private long lastId;

    public List<MmNotice> getList() {
        return list != null ? list : new ArrayList<>();
    }

    public void setList(List<MmNotice> list) {
        this.list = list;
    }

    public long getLastId() {
        return lastId;
    }

    public void setLastId(long lastId) {
        this.lastId = lastId;
    }
}
