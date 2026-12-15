package cn.zmvip.z888.model;

public class ChatMessage {
    private int id;
    private int fromUserId;
    private int toUserId;
    private String messageType;
    private String content;
    private int fileId;
    private int isRead;
    private String createdAt;
    private String updatedAt;
    
    private User fromUser;
    private User toUser;
    
    public int getId() {
        return id;
    }
    
    public void setId(int id) {
        this.id = id;
    }
    
    public int getFromUserId() {
        return fromUserId;
    }
    
    public void setFromUserId(int fromUserId) {
        this.fromUserId = fromUserId;
    }
    
    public int getToUserId() {
        return toUserId;
    }
    
    public void setToUserId(int toUserId) {
        this.toUserId = toUserId;
    }
    
    public String getMessageType() {
        return messageType;
    }
    
    public void setMessageType(String messageType) {
        this.messageType = messageType;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    public int getFileId() {
        return fileId;
    }
    
    public void setFileId(int fileId) {
        this.fileId = fileId;
    }
    
    public int getIsRead() {
        return isRead;
    }
    
    public void setIsRead(int isRead) {
        this.isRead = isRead;
    }
    
    public String getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
    
    public String getUpdatedAt() {
        return updatedAt;
    }
    
    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
    
    public User getFromUser() {
        return fromUser;
    }
    
    public void setFromUser(User fromUser) {
        this.fromUser = fromUser;
    }
    
    public User getToUser() {
        return toUser;
    }
    
    public void setToUser(User toUser) {
        this.toUser = toUser;
    }
    
    public boolean isText() {
        return "text".equals(messageType);
    }
    
    public boolean isImage() {
        return "image".equals(messageType);
    }
    
    public boolean isRead() {
        return isRead == 1;
    }
}
