package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class MmAppRelease {
    private long id;
    private String platform;
    private String version;
    private int build;
    @SerializedName("file_name")
    private String fileName;
    @SerializedName("file_url")
    private String fileUrl;
    @SerializedName("file_size")
    private long fileSize;
    private String changelog;
    @SerializedName("force_update")
    private int forceUpdate;
    @SerializedName("published_at")
    private String publishedAt;

    public long getId() {
        return id;
    }

    public String getPlatform() {
        return platform;
    }

    public String getVersion() {
        return version;
    }

    public int getBuild() {
        return build;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public long getFileSize() {
        return fileSize;
    }

    public String getChangelog() {
        return changelog;
    }

    public int getForceUpdate() {
        return forceUpdate;
    }

    public String getPublishedAt() {
        return publishedAt;
    }
}
