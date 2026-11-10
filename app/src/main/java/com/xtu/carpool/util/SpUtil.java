package com.xtu.carpool.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * SharedPreferences 工具：
 * 1. 本地保存登录状态（user_id）
 * 2. 本地保存最近用过的 3 条常用路线，供发布页一键填入
 */
public class SpUtil {

    private static final String NAME = "carpool_sp";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_RECENT = "recent_routes";
    private static final String KEY_LAST_PHONE = "last_phone";
    private static final String KEY_LAST_STU = "last_stu";
    private static final String KEY_EMERGENCY = "emergency_phone";
    private static final String ITEM_SPLIT = ";;";
    private static final String FIELD_SPLIT = "|";
    private static final int MAX_RECENT = 3;

    private static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static void saveUserId(Context context, int userId) {
        sp(context).edit().putInt(KEY_USER_ID, userId).apply();
    }

    /** 退出登录：清除本地保存的 user_id */
    public static void clearUserId(Context context) {
        sp(context).edit().remove(KEY_USER_ID).apply();
    }

    /** 未登录返回 -1 */
    public static int getUserId(Context context) {
        return sp(context).getInt(KEY_USER_ID, -1);
    }

    /** 记住上次登录用的手机号和学号，下次打开自动填好 */
    public static void saveLastAccount(Context context, String phone, String stuId) {
        sp(context).edit()
                .putString(KEY_LAST_PHONE, phone == null ? "" : phone)
                .putString(KEY_LAST_STU, stuId == null ? "" : stuId)
                .apply();
    }

    public static String getLastPhone(Context context) {
        return sp(context).getString(KEY_LAST_PHONE, "");
    }

    /** 紧急联系人：详情页「短信报平安」用 */
    public static void saveEmergencyPhone(Context context, String phone) {
        sp(context).edit().putString(KEY_EMERGENCY, phone == null ? "" : phone).apply();
    }

    public static String getEmergencyPhone(Context context) {
        return sp(context).getString(KEY_EMERGENCY, "");
    }

    public static String getLastStuId(Context context) {
        return sp(context).getString(KEY_LAST_STU, "");
    }

    /** 发布成功后记一条常用路线，重复的提到最前面，最多保留 3 条 */
    public static void saveRecentRoute(Context context, String start, String end) {
        if (start == null || end == null || start.isEmpty() || end.isEmpty()) {
            return;
        }
        String item = start + FIELD_SPLIT + end;
        String raw = sp(context).getString(KEY_RECENT, "");
        StringBuilder sb = new StringBuilder(item);
        int count = 1;
        if (raw != null && !raw.isEmpty()) {
            for (String old : raw.split(ITEM_SPLIT)) {
                if (old.isEmpty() || old.equals(item)) {
                    continue;
                }
                if (count >= MAX_RECENT) {
                    break;
                }
                sb.append(ITEM_SPLIT).append(old);
                count++;
            }
        }
        sp(context).edit().putString(KEY_RECENT, sb.toString()).apply();
    }

    /** 读取常用路线，每项为 {出发地, 目的地} */
    public static List<String[]> getRecentRoutes(Context context) {
        List<String[]> out = new ArrayList<>();
        String raw = sp(context).getString(KEY_RECENT, "");
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String item : raw.split(ITEM_SPLIT)) {
            String[] parts = item.split("\\|");
            if (parts.length == 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
                out.add(new String[]{parts[0], parts[1]});
            }
        }
        return out;
    }
}
