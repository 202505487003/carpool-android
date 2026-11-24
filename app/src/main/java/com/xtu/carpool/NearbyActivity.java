package com.xtu.carpool;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.adapter.NearbyAdapter;
import com.xtu.carpool.model.Trip;
import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.LocUtil;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 附近 · 即刻就走
 * 只显示「即刻拼」行程：15 分钟内有效、带出发地经纬度、按距你远近排序。
 * 定位拿不到时不阻塞使用，退化为按出发时间排序。
 */
public class NearbyActivity extends AppCompatActivity {

    private static final int REQ_LOC = 100;
    /** 只看 3 公里内的人 */
    private static final double RADIUS_METERS = 3000;

    private NearbyAdapter adapter;
    private TextView statusView;
    private TextView emptyView;
    private double myLat = 0;
    private double myLng = 0;
    private boolean located = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            // 每 15 秒刷新一次倒计时，失效的即刻拼从列表里摘掉
            adapter.dropExpired();
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nearby);

        statusView = findViewById(R.id.tv_loc_status);
        emptyView = findViewById(R.id.tv_nearby_empty);

        RecyclerView rv = findViewById(R.id.rv_nearby);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NearbyAdapter(this);
        adapter.setOnItemClickListener(trip -> {
            Intent intent = new Intent(this, TripDetailActivity.class);
            intent.putExtra("tripId", trip.getTripId());
            startActivity(intent);
        });
        rv.setAdapter(adapter);

        findViewById(R.id.tv_nearby_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_relocate).setOnClickListener(v -> requestLocation());

        Button publishBtn = findViewById(R.id.btn_publish_instant);
        publishBtn.setOnClickListener(v -> {
            Intent intent = new Intent(this, PublishActivity.class);
            intent.putExtra("instant", true);
            startActivity(intent);
        });

        requestLocation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.postDelayed(tick, 15000);
        loadNearby();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    private void requestLocation() {
        if (!LocUtil.hasPermission(this)) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
            return;
        }
        double[] loc = LocUtil.lastLocation(this);
        if (loc == null) {
            statusView.setText("正在定位… 若长时间没有结果，请到手机设置里给本应用开启定位，或到室外再试");
            loadNearby();
            return;
        }
        myLat = loc[0];
        myLng = loc[1];
        located = true;
        statusView.setText(LocUtil.onlyCoarse(this)
                ? "已拿到大致位置（约几百米误差），距离仅供参考"
                : "已定位，按距你远近排序");
        loadNearby();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOC) {
            if (LocUtil.hasPermission(this)) {
                requestLocation();
            } else {
                statusView.setText("没有定位权限，先按出发时间排序；开启定位后才会显示「距你多远」");
                loadNearby();
            }
        }
    }

    private void loadNearby() {
        HttpUtil.get("/api/trip/instant", new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    if (nearbyItems().isEmpty()) {
                        showEmpty("网络没连上，暂时拉不到附近的人，下拉或稍后再试");
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                final List<Trip> items = new ArrayList<>();
                try {
                    JSONObject json = new JSONObject(resp);
                    JSONArray arr = json.optJSONArray("data");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) {
                                continue;
                            }
                            Trip t = Trip.fromJson(o);
                            if (!t.isInstant()) {
                                continue;
                            }
                            if ("deleted".equals(t.getStatus()) || "full".equals(t.getStatus())) {
                                continue;
                                }
                            if (t.isExpired()) {
                                continue;
                            }
                            if (t.getSeatLeft() == null || t.getSeatLeft() <= 0) {
                                continue;
                            }
                            double dist = located ? t.distanceMeters(myLat, myLng) : -1;
                            if (located && dist >= 0 && dist > RADIUS_METERS) {
                                continue;
                            }
                            items.add(t);
                        }
                    }
                } catch (JSONException ignored) {
                }
                runOnUiThread(() -> {
                    sort(items);
                    adapter.setData(items);
                    if (items.isEmpty()) {
                        showEmpty(located
                                ? "3 公里内暂时没有即刻就走的人。你可以点下面「我现在就走」，发一趟等别人来"
                                : "附近还没有即刻就走的人。开启定位后能看到「距你多远」，也可以自己发一趟");
                    } else {
                        emptyView.setVisibility(View.GONE);
                    }
                });
            }
        });
    }

    private void sort(List<Trip> items) {
        Collections.sort(items, (a, b) -> {
            if (located) {
                double da = a.distanceMeters(myLat, myLng);
                double db = b.distanceMeters(myLat, myLng);
                if (da >= 0 && db >= 0 && Math.abs(da - db) > 50) {
                    return da < db ? -1 : 1;
                }
            }
            String ta = a.getDepartTime() == null ? "" : a.getDepartTime();
            String tb = b.getDepartTime() == null ? "" : b.getDepartTime();
            return ta.compareTo(tb);
        });
    }

    private List<Trip> nearbyItems() {
        return adapter.getData();
    }

    private void showEmpty(String text) {
        emptyView.setText(text);
        emptyView.setVisibility(View.VISIBLE);
    }
}
