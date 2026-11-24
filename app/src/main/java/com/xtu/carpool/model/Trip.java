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
    /** 即刻拼：出发地纬度，普通行程为 0 */
    private double lat = 0;
    /** 即刻拼：出发地经度，普通行程为 0 */
    private double lng = 0;
    /** normal 普通预约行程 / instant 即刻拼（附近可见、15 分钟有效） */
    private String mode = "normal";
    /** 即刻拼的失效时间，ISO 时间字符串；空串表示不失效 */
    private String expireAt = "";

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
        t.lat = obj.optDouble("lat", 0);
        t.lng = obj.optDouble("lng", 0);
        t.mode = obj.optString("mode", "normal");
        t.expireAt = obj.optString("expireAt", "");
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


    /** 是否即刻拼行程 */
    public boolean isInstant() {
        return "instant".equals(mode);
    }

    /** 距你多远：没有坐标时返回空字符串，调用方直接隐藏 */
    public String getDistanceText(double myLat, double myLng) {
        double meters = distanceMeters(myLat, myLng);
        if (meters < 0) {
            return "";
        }
        if (meters < 1000) {
            return "距你 " + (Math.round(meters / 10.0) * 10) + " 米";
        }
        return String.format(Locale.CHINA, "距你 %.1f 公里", meters / 1000.0);
    }

    /** 两点间距离（米），任意一方没有坐标时返回 -1 */
    public double distanceMeters(double myLat, double myLng) {
        if (lat == 0 || lng == 0 || myLat == 0 || myLng == 0) {
            return -1;
        }
        double r = 6371000.0;
        double dLat = Math.toRadians(lat - myLat);
        double dLng = Math.toRadians(lng - myLng);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(myLat)) * Math.cos(Math.toRadians(lat))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    /** 即刻拼还剩多久失效，形如「还剩 08:12」；已失效或不是即刻拼返回空串 */
    public String getExpireCountdownText() {
        long left = expireMillis() - System.currentTimeMillis();
        if (left <= 0) {
            return "";
        }
        long mm = left / 60000L;
        long ss = (left % 60000L) / 1000L;
        return String.format(Locale.CHINA, "还剩 %02d:%02d", mm, ss);
    }

    /** 是否已经超过失效时间 */
    public boolean isExpired() {
        long t = expireMillis();
        return t > 0 && t <= System.currentTimeMillis();
    }

    private long expireMillis() {
        if (expireAt == null || expireAt.isEmpty()) {
            return 0;
        }
        try {
            return java.time.OffsetDateTime.parse(expireAt).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }
        try {
            return java.time.LocalDateTime.parse(expireAt)
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).parse(expireAt)
                    .getTime();
        } catch (Exception ignored) {
        }
        return 0;
    }

    public double getLat() {
        return lat;
    }

    public double getLng() {
        return lng;
    }

    public String getMode() {
        return mode;
    }

    public String getExpireAt() {
        return expireAt;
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
