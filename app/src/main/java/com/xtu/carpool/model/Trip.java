package com.xtu.carpool.model;

import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 行程实体，对应后端 trip 表 / Trip.java，
 * 字段名与后端 JSON 的驼峰命名一致。
 */
public class Trip {

    private Integer tripId;
    private Integer userId;
    private String startPlace;
    private String endPlace;
    private String departTime;
    private Integer seatLeft;
    private String contact;
    private String remark;
    private String status;
    private String createTime;

    /** 从后端返回的 JSONObject 解析为 Trip 对象 */
    public static Trip fromJson(JSONObject obj) {
        Trip t = new Trip();
        t.tripId = obj.optInt("tripId", -1);
        t.userId = obj.optInt("userId", -1);
        t.startPlace = obj.optString("startPlace");
        t.endPlace = obj.optString("endPlace");
        t.departTime = obj.optString("departTime");
        t.seatLeft = obj.optInt("seatLeft", 0);
        t.contact = obj.optString("contact");
        t.remark = obj.optString("remark");
        t.status = obj.optString("status");
        t.createTime = obj.optString("createTime");
        return t;
    }

    /**
     * 距离出发还有多久：用于列表倒计时标签。
     * 解析失败或没有时间返回空字符串，调用方直接隐藏标签即可。
     */
    public String getCountdownText() {
        if (departTime == null || departTime.isEmpty()) {
            return "";
        }
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        Date time;
        try {
            time = fmt.parse(departTime);
        } catch (ParseException e) {
            return "";
        }
        if (time == null) {
            return "";
        }
        long diff = time.getTime() - System.currentTimeMillis();
        if (diff <= 0) {
            return "已出发";
        }
        long minutes = diff / 60000L;
        if (minutes < 60) {
            return Math.max(minutes, 1) + " 分钟后出发";
        }
        long hours = minutes / 60L;
        if (hours < 24) {
            return hours + " 小时后出发";
        }
        long days = hours / 24L;
        if (days == 1) {
            return "明天出发";
        }
        return days + " 天后出发";
    }

    public Integer getTripId() {
        return tripId;
    }

    public void setTripId(Integer tripId) {
        this.tripId = tripId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getStartPlace() {
        return startPlace;
    }

    public void setStartPlace(String startPlace) {
        this.startPlace = startPlace;
    }

    public String getEndPlace() {
        return endPlace;
    }

    public void setEndPlace(String endPlace) {
        this.endPlace = endPlace;
    }

    public String getDepartTime() {
        return departTime;
    }

    public void setDepartTime(String departTime) {
        this.departTime = departTime;
    }

    public Integer getSeatLeft() {
        return seatLeft;
    }

    public void setSeatLeft(Integer seatLeft) {
        this.seatLeft = seatLeft;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCreateTime() {
        return createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }
}
