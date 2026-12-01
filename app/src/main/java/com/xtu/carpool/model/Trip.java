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
    /** 人均分摊金额，0 表示没填（不涉及费用） */
    private double price = 0;
    /** 发起人确认到达的时间，空串表示还在路上 */
    private String arrivedTime = "";
    /** 发布时填的大概价格区间（元） */
    private double priceMin = 0;
    private double priceMax = 0;
    /** 到达后发起人填的实收金额（元） */
    private double finalPrice = 0;

    /** 从后端返回的 JSONObject 解析为 Trip 对象 */
    public static Trip fromJson(JSONObject obj) {
        Trip t = new Trip();
        t.tripId = obj.optInt("tripId", -1);
        t.userId = obj.optInt("userId", -1);
        t.startPlace = str(obj, "startPlace", "");
        t.endPlace = str(obj, "endPlace", "");
        t.departTime = str(obj, "departTime", "");
        t.seatLeft = obj.optInt("seatLeft", 0);
        t.contact = str(obj, "contact", "");
        t.remark = str(obj, "remark", "");
        t.status = str(obj, "status", "normal");
        t.createTime = str(obj, "createTime", "");
        t.lat = obj.optDouble("lat", 0);
        t.lng = obj.optDouble("lng", 0);
        t.mode = str(obj, "mode", "normal");
        t.expireAt = str(obj, "expireAt", "");
        t.price = obj.optDouble("price", 0);
        t.arrivedTime = str(obj, "arrived_time", "");
        t.priceMin = obj.optDouble("price_min", 0);
        t.priceMax = obj.optDouble("price_max", 0);
        t.finalPrice = obj.optDouble("final_price", 0);
        return t;
    }

    /**
     * 取字符串字段。云端没填的列返回的是 JSON null，
     * optString 会把它变成字符串 "null"，导致「已到达」被误判成已到达，这里统一转成默认值。
     */
    private static String str(JSONObject obj, String key, String def) {
        Object v = obj.opt(key);
        if (v == null || v == JSONObject.NULL) {
            return def;
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty() || "null".equals(s) || "undefined".equals(s)) {
            return def;
        }
        return s;
    }

    public double getPriceMin() {
        return priceMin;
    }

    public double getPriceMax() {
        return priceMax;
    }

    public double getFinalPrice() {
        return finalPrice;
    }

    /** 卡片上的价格文案：区间用 8~15 元，单值用 约 10 元，没填返回空串 */
    public String priceText() {
        if (priceMin > 0 && priceMax > 0) {
            if (priceMin == priceMax) {
                return "约 " + num(priceMin) + " 元";
            }
            return num(Math.min(priceMin, priceMax)) + "~" + num(Math.max(priceMin, priceMax)) + " 元";
        }
        if (priceMin > 0) {
            return "约 " + num(priceMin) + " 元起";
        }
        if (priceMax > 0) {
            return "不超过 " + num(priceMax) + " 元";
        }
        return "";
    }

    /** 已结算时展示实收金额 */
    public String settleText() {
        if (finalPrice <= 0) {
            return "";
        }
        return "实付 " + num(finalPrice) + " 元/人";
    }

    private static String num(double v) {
        if (v == Math.floor(v)) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.CHINA, "%.1f", v);
    }

    public double getPrice() {
        return price;
    }

    public String getArrivedTime() {
        return arrivedTime;
    }

    /** 是否已确认到达 */
    public boolean isArrived() {
        return "arrived".equals(status) || (arrivedTime != null && !arrivedTime.isEmpty());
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
