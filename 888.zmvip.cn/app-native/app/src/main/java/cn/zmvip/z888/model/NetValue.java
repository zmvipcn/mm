package cn.zmvip.z888.model;

public class NetValue {
    private int id;
    private int userId;
    private String valueDate;
    private double netValue;
    private double totalAsset;
    private double totalShares;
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
    
    public String getValueDate() {
        return valueDate;
    }
    
    public void setValueDate(String valueDate) {
        this.valueDate = valueDate;
    }
    
    public double getNetValue() {
        return netValue;
    }
    
    public void setNetValue(double netValue) {
        this.netValue = netValue;
    }
    
    public double getTotalAsset() {
        return totalAsset;
    }
    
    public void setTotalAsset(double totalAsset) {
        this.totalAsset = totalAsset;
    }
    
    public double getTotalShares() {
        return totalShares;
    }
    
    public void setTotalShares(double totalShares) {
        this.totalShares = totalShares;
    }
    
    public String getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
