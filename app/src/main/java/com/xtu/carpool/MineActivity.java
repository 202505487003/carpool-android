package com.xtu.carpool;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.adapter.TripAdapter;
import com.xtu.carpool.model.Trip;
import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.SpUtil;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 页面5：我的发布
 * 展示本人发布的行程，支持「标记已满」「删除（逻辑删除）」；
 * 顶部新增一行统计：共几趟、几趟已满、还能拼几个人。
 */
public class MineActivity extends AppCompatActivity {

    private TripAdapter adapter;
    private final List<Trip> tripList = new ArrayList<>();
    private TextView statView;
    /** 我所有行程的 id，拼成 1,2,3 传给拼车申请页 */
    private String tripIds = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mine);

        if (SpUtil.getUserId(this) <= 0) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        statView = findViewById(R.id.tv_mine_stat);

        RecyclerView recyclerView = findViewById(R.id.rv_mine_list);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        adapter = new TripAdapter(this);
        adapter.setMine(true);
        adapter.setData(tripList);
        // 已满的行程再点一次即取消已满，恢复 normal
        adapter.setOnFullClickListener(trip ->
                updateStatus(trip, "full".equals(trip.getStatus()) ? "normal" : "full"));
        adapter.setOnDeleteClickListener(trip -> updateStatus(trip, "deleted"));
        recyclerView.setAdapter(adapter);

        loadMine();

        // 拼车申请：看谁申请了我的车，同意 / 拒绝 / 移除
        Button bookingsBtn = findViewById(R.id.btn_bookings);
        bookingsBtn.setOnClickListener(v -> {
            if (tripIds.isEmpty()) {
                Toast.makeText(this, "还没有发布行程，暂时没有申请", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(this, BookingActivity.class);
            intent.putExtra("tripIds", tripIds);
            startActivity(intent);
        });

        // 换绑手机号：换了手机号但学号没变的同学走这里
        Button changePwdBtn = findViewById(R.id.btn_changepwd);
        changePwdBtn.setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));

        Button rebindBtn = findViewById(R.id.btn_rebind);
        rebindBtn.setOnClickListener(v -> startActivity(new Intent(this, RebindActivity.class)));

        // 退出登录：清除本地登录状态，回到登录页（用于换账号）
        Button logoutBtn = findViewById(R.id.btn_logout);
        logoutBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage("退出后需要重新输入手机号和密码登录，确定吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("退出", (dialog, which) -> doLogout())
                .show());
    }

    /** 退出登录：清除本地 user_id 并回到登录页 */
    private void doLogout() {
        SpUtil.clearUserId(this);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void loadMine() {
        int userId = SpUtil.getUserId(this);
        HttpUtil.get("/api/trip/mine?userId=" + userId, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MineActivity.this,
                        "加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    List<Trip> list = new ArrayList<>();
                    if (json.optInt("code", -1) == 200) {
                        JSONArray arr = json.getJSONArray("data");
                        for (int i = 0; i < arr.length(); i++) {
                            list.add(Trip.fromJson(arr.getJSONObject(i)));
                        }
                    }
                    List<Trip> finalList = list;
                    runOnUiThread(() -> {
                        tripList.clear();
                        tripList.addAll(finalList);
                        adapter.setData(tripList);
                        StringBuilder ids = new StringBuilder();
                        for (Trip t : tripList) {
                            if (t.getTripId() == null || t.getTripId() <= 0) {
                                continue;
                            }
                            if (ids.length() > 0) {
                                ids.append(',');
                            }
                            ids.append(t.getTripId());
                        }
                        tripIds = ids.toString();
                        refreshStat();
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(MineActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    /** 概览：共 N 趟 · 已满 M 趟 · 还需 K 人 */
    private void refreshStat() {
        if (statView == null) {
            return;
        }
        int total = tripList.size();
        if (total == 0) {
            statView.setText("还没有发布行程，去首页右上角发一条试试");
            return;
        }
        int full = 0;
        int seats = 0;
        for (Trip t : tripList) {
            if ("full".equals(t.getStatus())) {
                full++;
            } else if (t.getSeatLeft() != null && t.getSeatLeft() > 0) {
                seats += t.getSeatLeft();
            }
        }
        statView.setText("共 " + total + " 趟 · 已满 " + full + " 趟 · 还需 " + seats + " 人");
    }

    /** 修改状态：full 标记已满 / normal 取消已满 / deleted 逻辑删除 */
    private void updateStatus(Trip trip, String status) {
        JSONObject body = new JSONObject();
        try {
            body.put("tripId", trip.getTripId());
            body.put("status", status);
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/trip/updateStatus", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MineActivity.this,
                        "操作失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) == 200) {
                        runOnUiThread(() -> {
                            Toast.makeText(MineActivity.this, toastOf(status),
                                    Toast.LENGTH_SHORT).show();
                            loadMine();
                        });
                    } else {
                        // 失败要把原因说出来，不能静默当成功
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(MineActivity.this,
                                "操作没成功：" + msg, Toast.LENGTH_LONG).show());
                    }
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(MineActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    /** 按目标状态给出提示文案 */
    private String toastOf(String status) {
        if ("full".equals(status)) {
            return "已标记为满员";
        }
        if ("normal".equals(status)) {
            return "已取消满员，重新出现在首页";
        }
        return "行程已删除";
    }
}
