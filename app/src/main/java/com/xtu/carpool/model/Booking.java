package com.xtu.carpool.model;

import org.json.JSONObject;

/**
 * 拼车申请记录，对应云端 booking 表。
 * status：pending 待确认 / accepted 已同意 / rejected 已拒绝 / cancelled 已拒绝或已移除
 */
public class Booking {

    private Integer bookingId;
    private Integer tripId;
    private Integer userId;
    private String contact;
    private String tripInfo;
    private String status;
    private String createTime;
    /** unpaid 未提醒 / reminded 已提醒待转账 / declared 乘客说已转 / paid 发起人已确认收款 */
    private String payStatus = "unpaid";
    /** 应付金额（发起人设置的人均分摊） */
    private double payAmount = 0;

    public static Booking fromJson(JSONObject obj) {
        Booking b = new Booking();
        b.bookingId = obj.optInt("bookingId", -1);
        b.tripId = obj.optInt("tripId", -1);
        b.userId = obj.optInt("userId", -1);
        b.contact = str(obj, "contact", "");
        b.tripInfo = str(obj, "tripInfo", "");
        b.status = str(obj, "status", "pending");
        b.createTime = str(obj, "createTime", "");
        b.payStatus = str(obj, "pay_status", "unpaid");
        b.payAmount = obj.optDouble("pay_amount", 0);
        return b;
    }

    /** 云端没填的列返回 JSON null，optString 会得到字符串 "null"，这里统一转成默认值 */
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

    /** 状态中文，给列表标签用 */
    public String statusText() {
        if (status == null) {
            return "待确认";
        }
        switch (status) {
            case "waiting":
                return "待确认";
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

    public String getPayStatus() {
        return payStatus;
    }

    public double getPayAmount() {
        return payAmount;
    }

    /** 付款状态中文，给卡片用 */
    public String payText() {
        if (payStatus == null || "unpaid".equals(payStatus)) {
            return "待发起人提醒付款";
        }
        if ("reminded".equals(payStatus)) {
            return "请付 " + trimAmount(payAmount) + " 元给发起人";
        }
        if ("declared".equals(payStatus)) {
            return "你已转账，等发起人确认";
        }
        if ("paid".equals(payStatus)) {
            return "已收款，交易完成";
        }
        return "";
    }

    private static String trimAmount(double v) {
        if (v <= 0) {
            return "0";
        }
        if (v == Math.floor(v)) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.CHINA, "%.2f", v);
    }
}
