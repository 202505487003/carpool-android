package com.xtu.carpool.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * SharedPreferences 工具：本地保存登录状态（user_id）
 */
public class SpUtil {

    private static final String NAME = "carpool_sp";
    private static final String KEY_USER_ID = "user_id";

    public static void saveUserId(Context context, int userId) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_USER_ID, userId)
                .apply();
    }

    /** 退出登录：清除本地保存的 user_id */
    public static void clearUserId(Context context) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_USER_ID)
                .apply();
    }

    /** 未登录返回 -1 */
    public static int getUserId(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
                .getInt(KEY_USER_ID, -1);
    }
}
