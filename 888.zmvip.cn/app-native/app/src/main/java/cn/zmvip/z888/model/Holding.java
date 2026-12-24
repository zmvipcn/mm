package cn.zmvip.z888.model;

public class Holding {
    private int id;
    private String stockCode;
    private String stockName;
    private int shares;
    private double costPrice;
    private double currentPrice;
    private double marketValue;
    private double profit;
    private double profitRatio;
    private double prevClose;
    private double changeAmount;
    private String source = "";
    private long planId;
    
    // 兼容方法
    public void setQuantity(int quantity) {
        this.shares = quantity;
    }
    
    public void setAvgCost(double avgCost) {
        this.costPrice = avgCost;
    }
    
    public void setProfitPercent(double profitPercent) {
        this.profitRatio = profitPercent;
    }
    
    public int getId() {
        return id;
    }
    
    public void setId(int id) {
        this.id = id;
    }
    
    public String getStockCode() {
        return stockCode;
    }
    
    public void setStockCode(String stockCode) {
        this.stockCode = stockCode;
    }
    
    public String getStockName() {
        return stockName;
    }
    
    public void setStockName(String stockName) {
        this.stockName = stockName;
    }
    
    public int getShares() {
        return shares;
    }
    
    public void setShares(int shares) {
        this.shares = shares;
    }
    
    public double getCostPrice() {
        return costPrice;
    }
    
    public void setCostPrice(double costPrice) {
        this.costPrice = costPrice;
    }
    
    public double getCurrentPrice() {
        return currentPrice;
    }
    
    public void setCurrentPrice(double currentPrice) {
        this.currentPrice = currentPrice;
    }
    
    public double getMarketValue() {
        return marketValue;
    }
    
    public void setMarketValue(double marketValue) {
        this.marketValue = marketValue;
    }
    
    public double getProfit() {
        return profit;
    }
    
    public void setProfit(double profit) {
        this.profit = profit;
    }
    
    public double getProfitRatio() {
        return profitRatio;
    }
    
    public void setProfitRatio(double profitRatio) {
        this.profitRatio = profitRatio;
    }

    public double getPrevClose() {
        return prevClose;
    }

    public void setPrevClose(double prevClose) {
        this.prevClose = prevClose;
    }

    public double getChangeAmount() {
        return changeAmount;
    }

    public void setChangeAmount(double changeAmount) {
        this.changeAmount = changeAmount;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public long getPlanId() {
        return planId;
    }

    public void setPlanId(long planId) {
        this.planId = planId;
    }
}
