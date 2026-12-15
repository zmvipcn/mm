package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class MmNotice {
    private long id;
    private String title;
    private String content;
    @SerializedName("created_at")
    private String createdAt;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public Notification toNotification() {
        Notification n = new Notification();
        n.setId((int) id);
        n.setTitle(title);
        n.setContent(content);
        n.setType("mm_notice");
        n.setCreatedAt(createdAt);
        n.setIsRead(0);
        return n;
    }
}
