package com.xtu.carpool.util;

import java.security.MessageDigest;

/**
 * 密码摘要：手机端先做 SHA-256，再发给云端，
 * 数据库里不出现明文密码。
 */
public final class HashUtil {

    private HashUtil() {
    }

    public static String sha256(String raw) {
        if (raw == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(raw.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                String hex = Integer.toHexString(b & 0xFF);
                if (hex.length() == 1) {
                    sb.append('0');
                }
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
