package cn.zmvip.z888.model;

import com.google.gson.annotations.SerializedName;

public class TodoItem {
    private String type;
    private int id;
    private String title;
    private String content;
    @SerializedName("created_at")
    private String createdAt;
    
    // 好友申请相关字段
    @SerializedName("user_id")
    private int userId;
    private String username;
    @SerializedName("real_name")
    private String realName;
    private String avatar;
    
    // 转账相关字段
    @SerializedName("transfer_id")
    private int transferId;
    @SerializedName("transfer_type")
    private String transferType;
    private double amount;
    @SerializedName("to_name")
    private String toName;
    @SerializedName("from_name")
    private String fromName;
    @SerializedName("from_user_id")
    private int fromUserId;
    @SerializedName("to_user_id")
    private int toUserId;
    @SerializedName("delete_requester_id")
    private int deleteRequesterId;
    @SerializedName("is_initiator")
    private boolean isInitiator;
    
    // 投资人变更请求相关字段
    @SerializedName("change_request_id")
    private int changeRequestId;
    @SerializedName("manager_id")
    private int managerId;
    @SerializedName("manager_name")
    private String managerName;
    @SerializedName("manager_username")
    private String managerUsername;
    @SerializedName("investor_id")
    private int investorId;
    @SerializedName("investor_name")
    private String investorName;
    @SerializedName("investor_username")
    private String investorUsername;
    @SerializedName("old_share_ratio")
    private double oldShareRatio;
    @SerializedName("new_share_ratio")
    private double newShareRatio;
    @SerializedName("old_start_date")
    private String oldStartDate;
    @SerializedName("new_start_date")
    private String newStartDate;
    @SerializedName("old_notes")
    private String oldNotes;
    @SerializedName("new_notes")
    private String newNotes;
    
    // 产品名称字段
    @SerializedName("product_name")
    private String productName;
    
    public String getType() {
        return type;
    }
    
    public void setType(String type) {
        this.type = type;
    }
    
    public int getId() {
        return id;
    }
    
    public void setId(int id) {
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
    
    public int getUserId() {
        return userId;
    }
    
    public void setUserId(int userId) {
        this.userId = userId;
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
    
    public String getAvatar() {
        return avatar;
    }
    
    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }
    
    public int getTransferId() {
        return transferId;
    }
    
    public void setTransferId(int transferId) {
        this.transferId = transferId;
    }
    
    public String getTransferType() {
        return transferType;
    }
    
    public void setTransferType(String transferType) {
        this.transferType = transferType;
    }
    
    public double getAmount() {
        return amount;
    }
    
    public void setAmount(double amount) {
        this.amount = amount;
    }
    
    public String getToName() {
        return toName;
    }
    
    public void setToName(String toName) {
        this.toName = toName;
    }
    
    public String getFromName() {
        return fromName;
    }
    
    public void setFromName(String fromName) {
        this.fromName = fromName;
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
    
    public int getDeleteRequesterId() {
        return deleteRequesterId;
    }
    
    public void setDeleteRequesterId(int deleteRequesterId) {
        this.deleteRequesterId = deleteRequesterId;
    }
    
    public int getChangeRequestId() {
        return changeRequestId;
    }
    
    public void setChangeRequestId(int changeRequestId) {
        this.changeRequestId = changeRequestId;
    }
    
    public int getManagerId() {
        return managerId;
    }
    
    public void setManagerId(int managerId) {
        this.managerId = managerId;
    }
    
    public String getManagerName() {
        return managerName;
    }
    
    public void setManagerName(String managerName) {
        this.managerName = managerName;
    }
    
    public String getManagerUsername() {
        return managerUsername;
    }
    
    public void setManagerUsername(String managerUsername) {
        this.managerUsername = managerUsername;
    }
    
    public double getOldShareRatio() {
        return oldShareRatio;
    }
    
    public void setOldShareRatio(double oldShareRatio) {
        this.oldShareRatio = oldShareRatio;
    }
    
    public double getNewShareRatio() {
        return newShareRatio;
    }
    
    public void setNewShareRatio(double newShareRatio) {
        this.newShareRatio = newShareRatio;
    }
    
    public String getOldStartDate() {
        return oldStartDate;
    }
    
    public void setOldStartDate(String oldStartDate) {
        this.oldStartDate = oldStartDate;
    }
    
    public String getNewStartDate() {
        return newStartDate;
    }
    
    public void setNewStartDate(String newStartDate) {
        this.newStartDate = newStartDate;
    }
    
    public String getOldNotes() {
        return oldNotes;
    }
    
    public void setOldNotes(String oldNotes) {
        this.oldNotes = oldNotes;
    }
    
    public String getNewNotes() {
        return newNotes;
    }
    
    public void setNewNotes(String newNotes) {
        this.newNotes = newNotes;
    }
    
    public int getInvestorId() {
        return investorId;
    }
    
    public void setInvestorId(int investorId) {
        this.investorId = investorId;
    }
    
    public String getInvestorName() {
        return investorName;
    }
    
    public void setInvestorName(String investorName) {
        this.investorName = investorName;
    }
    
    public String getInvestorUsername() {
        return investorUsername;
    }
    
    public void setInvestorUsername(String investorUsername) {
        this.investorUsername = investorUsername;
    }
    
    public boolean isInitiator() {
        return isInitiator;
    }
    
    public void setInitiator(boolean initiator) {
        isInitiator = initiator;
    }
    
    public String getProductName() {
        return productName;
    }
    
    public void setProductName(String productName) {
        this.productName = productName;
    }
}
