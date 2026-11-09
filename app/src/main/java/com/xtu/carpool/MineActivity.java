package com.xtu.carpool;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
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
 * 展示本人发布的行程，支持「标记已满」「删除（逻辑删除）」。
 */
public class MineActivity extends AppCompatActivity {

    private TripAdapter adapter;
    private final List<Trip> tripList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mine);

        if (SpUtil.getUserId(this) <= 0) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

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

        // 退出登录：清除本地登录状态，回到登录页（用于换账号）
        Button logoutBtn = findViewById(R.id.btn_logout);
        logoutBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage("退出后需要重新输入手机号和学号登录，确定吗？")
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
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(MineActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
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
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(MineActivity.this, msg,
                                Toast.LENGTH_SHORT).show());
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
