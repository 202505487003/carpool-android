package com.xtu.carpool.model;

import org.json.JSONObject;

/**
 * 拼车申请 / 候补记录，对应云端 booking 表。
 * status：pending 待确认 / waiting 候补中 / accepted 已同意 / rejected 已拒绝 / cancelled 已取消
 */
public class Booking {

    private Integer bookingId;
    private Integer tripId;
    private Integer userId;
    private String contact;
    private String tripInfo;
    private String status;
    private String createTime;

    public static Booking fromJson(JSONObject obj) {
        Booking b = new Booking();
        b.bookingId = obj.optInt("bookingId", -1);
        b.tripId = obj.optInt("tripId", -1);
        b.userId = obj.optInt("userId", -1);
        b.contact = obj.optString("contact");
        b.tripInfo = obj.optString("tripInfo");
        b.status = obj.optString("status", "pending");
        b.createTime = obj.optString("createTime");
        return b;
    }

    /** 状态中文，给列表标签用 */
    public String statusText() {
        if (status == null) {
            return "待确认";
        }
        switch (status) {
            case "waiting":
                return "候补中";
            case "accepted":
                return "已同意";
            case "rejected":
                return "已拒绝";
            case "cancelled":
                return "已取消";
            default:
                return "待确认";
        }
    }

    public Integer getBookingId() {
        return bookingId;
    }

    public Integer getTripId() {
        return tripId;
    }

    public Integer getUserId() {
        return userId;
    }

    public String getContact() {
        return contact;
    }

    public String getTripInfo() {
        return tripInfo;
    }

    public String getStatus() {
        return status;
    }

    public String getCreateTime() {
        return createTime;
    }
}
