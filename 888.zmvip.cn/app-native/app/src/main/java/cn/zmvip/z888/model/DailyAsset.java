package cn.zmvip.z888.model;

public class DailyAsset {
    private int id;
    private int userId;
    private String assetDate;
    private double totalAsset;
    private double cash;
    private double stockValue;
    private double dailyProfit;
    private double dailyRate;
    private double weeklyProfit;
    private double monthlyProfit;
    private double netValue;
    private Double calculatedDailyProfit;
    private Double calculatedDailyRate;
    private Double shanghaiIndexRate;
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
    
    public String getAssetDate() {
        return assetDate;
    }
    
    public void setAssetDate(String assetDate) {
        this.assetDate = assetDate;
    }
    
    public double getTotalAsset() {
        return totalAsset;
    }
    
    public void setTotalAsset(double totalAsset) {
        this.totalAsset = totalAsset;
    }
    
    public double getCash() {
        return cash;
    }
    
    public void setCash(double cash) {
        this.cash = cash;
    }
    
    public double getStockValue() {
        return stockValue;
    }
    
    public void setStockValue(double stockValue) {
        this.stockValue = stockValue;
    }
    
    public double getDailyProfit() {
        return dailyProfit;
    }
    
    public void setDailyProfit(double dailyProfit) {
        this.dailyProfit = dailyProfit;
    }
    
    public double getDailyRate() {
        return dailyRate;
    }
    
    public void setDailyRate(double dailyRate) {
        this.dailyRate = dailyRate;
    }
    
    public double getWeeklyProfit() {
        return weeklyProfit;
    }
    
    public void setWeeklyProfit(double weeklyProfit) {
        this.weeklyProfit = weeklyProfit;
    }
    
    public double getMonthlyProfit() {
        return monthlyProfit;
    }
    
    public void setMonthlyProfit(double monthlyProfit) {
        this.monthlyProfit = monthlyProfit;
    }
    
    public double getNetValue() {
        return netValue;
    }
    
    public void setNetValue(double netValue) {
        this.netValue = netValue;
    }
    
    public Double getCalculatedDailyProfit() {
        return calculatedDailyProfit;
    }
    
    public void setCalculatedDailyProfit(Double calculatedDailyProfit) {
        this.calculatedDailyProfit = calculatedDailyProfit;
    }
    
    public Double getCalculatedDailyRate() {
        return calculatedDailyRate;
    }
    
    public void setCalculatedDailyRate(Double calculatedDailyRate) {
        this.calculatedDailyRate = calculatedDailyRate;
    }
    
    public Double getShanghaiIndexRate() {
        return shanghaiIndexRate;
    }
    
    public void setShanghaiIndexRate(Double shanghaiIndexRate) {
        this.shanghaiIndexRate = shanghaiIndexRate;
    }
    
    public String getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
