package cn.zmvip.z888.model;

import java.io.Serializable;

public class Product implements Serializable {
    private int id;
    private String name;
    private String productType;
    private String dividendMethod;
    private double dividendRatio;
    private int status;
    private String remark;
    private int sortOrder;
    private String displayName;
    private int userStatus;
    private int canDisable;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getProductType() {
        return productType;
    }

    public void setProductType(String productType) {
        this.productType = productType;
    }

    public String getDividendMethod() {
        return dividendMethod;
    }

    public void setDividendMethod(String dividendMethod) {
        this.dividendMethod = dividendMethod;
    }

    public double getDividendRatio() {
        return dividendRatio;
    }

    public void setDividendRatio(double dividendRatio) {
        this.dividendRatio = dividendRatio;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public int getUserStatus() {
        return userStatus;
    }

    public void setUserStatus(int userStatus) {
        this.userStatus = userStatus;
    }

    public int getCanDisable() {
        return canDisable;
    }

    public void setCanDisable(int canDisable) {
        this.canDisable = canDisable;
    }
}
