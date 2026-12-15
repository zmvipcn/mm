package cn.zmvip.z888.model;

public class PersonalInvestTransfer {
    private int id;
    private int fromUserId;
    private int toUserId;
    private String transferType;
    private double amount;
    private double shares;
    private double pricePerShare;
    private double remainingShares;
    private String transferDate;
    private String notes;
    private int confirmed;
    private String confirmedAt;
    private String fromName;
    private String toName;
    private boolean isIncoming;
    private String displayType;
    private String createdAt;
    private String productId;
    private String productName;
    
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
    
    public double getShares() {
        return shares;
    }
    
    public void setShares(double shares) {
        this.shares = shares;
    }
    
    public double getPricePerShare() {
        return pricePerShare;
    }
    
    public void setPricePerShare(double pricePerShare) {
        this.pricePerShare = pricePerShare;
    }
    
    public double getRemainingShares() {
        return remainingShares;
    }
    
    public void setRemainingShares(double remainingShares) {
        this.remainingShares = remainingShares;
    }
    
    public String getTransferDate() {
        return transferDate;
    }
    
    public void setTransferDate(String transferDate) {
        this.transferDate = transferDate;
    }
    
    public String getNotes() {
        return notes;
    }
    
    public void setNotes(String notes) {
        this.notes = notes;
    }
    
    public int getConfirmed() {
        return confirmed;
    }
    
    public void setConfirmed(int confirmed) {
        this.confirmed = confirmed;
    }
    
    public String getConfirmedAt() {
        return confirmedAt;
    }
    
    public void setConfirmedAt(String confirmedAt) {
        this.confirmedAt = confirmedAt;
    }
    
    public String getFromName() {
        return fromName;
    }
    
    public void setFromName(String fromName) {
        this.fromName = fromName;
    }
    
    public String getToName() {
        return toName;
    }
    
    public void setToName(String toName) {
        this.toName = toName;
    }
    
    public boolean isIncoming() {
        return isIncoming;
    }
    
    public void setIncoming(boolean incoming) {
        isIncoming = incoming;
    }
    
    public String getDisplayType() {
        return displayType;
    }
    
    public void setDisplayType(String displayType) {
        this.displayType = displayType;
    }
    
    public String getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }
}
