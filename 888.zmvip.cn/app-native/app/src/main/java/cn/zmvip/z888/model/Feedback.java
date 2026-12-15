package cn.zmvip.z888.model;

public class Feedback {
    private int id;
    private int userId;
    private String title;
    private String content;
    private String type;
    private String status;
    private String adminReply;
    private String repliedAt;
    private String username;
    private String realName;
    private String createdAt;
    
    public int getId() {
        return id;
    }
    
    public void setId(int id) {
        this.id = id;
    }
    
    public int getUserId() {
        return userId;
    }
    
    public void setUserId(int userId) {
        this.userId = userId;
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
    
    public String getType() {
        return type;
    }
    
    public void setType(String type) {
        this.type = type;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public String getAdminReply() {
        return adminReply;
    }
    
    public void setAdminReply(String adminReply) {
        this.adminReply = adminReply;
    }
    
    public String getRepliedAt() {
        return repliedAt;
    }
    
    public void setRepliedAt(String repliedAt) {
        this.repliedAt = repliedAt;
    }
    
    public String getUsername() {
        return username;
    }
    
    public void setUsername(String username) {
        this.username = username;
    }
    
    public String getRealName() {
        return realName;
    }
    
    public void setRealName(String realName) {
        this.realName = realName;
    }
    
    public String getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
    
    public String getTypeName() {
        if ("bug".equals(type)) return "问题反馈";
        if ("suggestion".equals(type)) return "功能建议";
        if ("question".equals(type)) return "使用咨询";
        return "其他";
    }
    
    public String getStatusName() {
        if ("pending".equals(status)) return "待处理";
        if ("processing".equals(status)) return "处理中";
        if ("resolved".equals(status)) return "已解决";
        if ("closed".equals(status)) return "已关闭";
        return status;
    }
}
