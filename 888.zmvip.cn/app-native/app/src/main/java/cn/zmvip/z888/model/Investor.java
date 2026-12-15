package cn.zmvip.z888.model;

import java.io.Serializable;

public class Investor implements Serializable {
    private int id;
    private int investorId;
    private int managerId;
    private double shareRatio;
    private String startDate;
    private String notes;
    private String status;
    private String username;
    private String realName;
    private String phone;
    private String email;
    private double totalShares;
    private double principal;
    private double totalAsset;
    private double profit;
    private String createdAt;
    
    public int getId() {
        return id;
    }
    
    public void setId(int id) {
        this.id = id;
    }
    
    public int getInvestorId() {
        return investorId;
    }
    
    public void setInvestorId(int investorId) {
        this.investorId = investorId;
    }
    
    public int getManagerId() {
        return managerId;
    }
    
    public void setManagerId(int managerId) {
        this.managerId = managerId;
    }
    
    public double getShareRatio() {
        return shareRatio;
    }
    
    public void setShareRatio(double shareRatio) {
        this.shareRatio = shareRatio;
    }
    
    public String getStartDate() {
        return startDate;
    }
    
    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }
    
    public String getNotes() {
        return notes;
    }
    
    public void setNotes(String notes) {
        this.notes = notes;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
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
    
    public String getPhone() {
        return phone;
    }
    
    public void setPhone(String phone) {
        this.phone = phone;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public double getTotalShares() {
        return totalShares;
    }
    
    public void setTotalShares(double totalShares) {
        this.totalShares = totalShares;
    }
    
    public double getPrincipal() {
        return principal;
    }
    
    public void setPrincipal(double principal) {
        this.principal = principal;
    }
    
    public double getTotalAsset() {
        return totalAsset;
    }
    
    public void setTotalAsset(double totalAsset) {
        this.totalAsset = totalAsset;
    }
    
    public double getProfit() {
        return profit;
    }
    
    public void setProfit(double profit) {
        this.profit = profit;
    }
    
    public String getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
    
    public String getDisplayName() {
        if (realName != null && !realName.isEmpty()) {
            return realName;
        }
        return username;
    }
    
    public boolean isActive() {
        return "active".equals(status);
    }
}
