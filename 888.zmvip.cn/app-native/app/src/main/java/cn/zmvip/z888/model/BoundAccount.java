package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class BoundAccount {

    @SerializedName("uid")
    private int uid;

    @SerializedName("username")
    private String username;

    @SerializedName("nickname")
    private String nickname;

    @SerializedName("avatar")
    private String avatar;

    @SerializedName("created_at")
    private String createdAt;

    public int getUid() {
        return uid;
    }

    public void setUid(int uid) {
        this.uid = uid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String displayName() {
        if (nickname != null && !nickname.trim().isEmpty()) {
            return nickname;
        }
        if (username != null && !username.trim().isEmpty()) {
            return username;
        }
        return String.valueOf(uid);
    }
}
