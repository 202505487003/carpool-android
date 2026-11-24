package com.xtu.carpool.util;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import java.util.List;

/**
 * 定位工具：只用系统 LocationManager 取「最后一次已知位置」，
 * 不申请后台定位、不接第三方定位 SDK，减少权限与依赖。
 */
public final class LocUtil {

    private LocUtil() {
    }

    public static boolean hasPermission(Context context) {
        boolean fine = ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        return fine || coarse;
    }

    /** 返回 {纬度, 经度}；拿不到返回 null */
    public static double[] lastLocation(Context context) {
        if (!hasPermission(context)) {
            return null;
        }
        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            return null;
        }
        Location best = null;
        List<String> providers = lm.getProviders(true);
        for (String provider : providers) {
            Location loc;
            try {
                loc = lm.getLastKnownLocation(provider);
            } catch (SecurityException e) {
                continue;
            } catch (Exception e) {
                continue;
            }
            if (loc == null) {
                continue;
            }
            if (best == null || loc.getTime() > best.getTime()) {
                best = loc;
            }
        }
        if (best == null) {
            return null;
        }
        return new double[]{best.getLatitude(), best.getLongitude()};
    }

    /** 定位权限是否允许「大致位置」即可（Android 12 起用户可能只给粗略定位） */
    public static boolean onlyCoarse(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return false;
        }
        return ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED;
    }
}
