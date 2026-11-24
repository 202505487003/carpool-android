package com.xtu.carpool;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.adapter.MyJoinAdapter;
import com.xtu.carpool.adapter.TripAdapter;
import com.xtu.carpool.model.Booking;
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
 * 拼车记录：每个成员自己的历史留痕。
 * 「我发起的」= 我发布且已确认到达的行程；
 * 「我参与的」= 我作为乘客、发起人已到达（已提醒付款/已转账/已收款）的行程。
 */
public class HistoryActivity extends AppCompatActivity {

    private TripAdapter mineAdapter;
    private MyJoinAdapter joinAdapter;
    private final List<Trip> mineList = new ArrayList<>();
    private final List<Booking> joinList = new ArrayList<>();
    private RecyclerView recyclerView;
    private TextView emptyView;
    private TextView statView;
    private Button mineBtn;
    private Button joinBtn;
    private boolean showingMine = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        if (SpUtil.getUserId(this) <= 0) {
            finish();
            return;
        }

        mineBtn = findViewById(R.id.btn_h_mine);
        joinBtn = findViewById(R.id.btn_h_join);
        emptyView = findViewById(R.id.tv_h_empty);
        statView = findViewById(R.id.tv_h_stat);
        recyclerView = findViewById(R.id.rv_h);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        mineAdapter = new TripAdapter(this);
        mineAdapter.setMine(false);
        mineAdapter.setData(mineList);

        joinAdapter = new MyJoinAdapter(this);
        joinAdapter.setData(joinList);

        findViewById(R.id.tv_h_back).setOnClickListener(v -> finish());
        mineBtn.setOnClickListener(v -> switchTab(true));
        joinBtn.setOnClickListener(v -> switchTab(false));

        switchTab(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (showingMine) {
            loadMine();
        } else {
            loadJoin();
        }
    }

    private void switchTab(boolean mine) {
        showingMine = mine;
        recyclerView.setAdapter(mine ? mineAdapter : joinAdapter);
        mineBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, mine ? R.color.primary : R.color.muted)));
        mineBtn.setTextColor(mine ? android.graphics.Color.WHITE
                : ContextCompat.getColor(this, R.color.text_gray));
        joinBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, mine ? R.color.muted : R.color.primary)));
        joinBtn.setTextColor(mine ? ContextCompat.getColor(this, R.color.text_gray)
                : android.graphics.Color.WHITE);
        emptyView.setText(mine ? "还没有已完成的发布记录" : "还没有已完成的拼车记录");
        if (mine) {
            loadMine();
        } else {
            loadJoin();
        }
    }

    /** 我发起的：只留已到达的（记录用） */
    private void loadMine() {
        HttpUtil.get("/api/trip/mine?userId=" + SpUtil.getUserId(this), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(HistoryActivity.this,
                        "加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    List<Trip> rows = new ArrayList<>();
                    if (json.optInt("code", -1) == 200) {
                        JSONArray arr = json.optJSONArray("data");
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                Trip t = Trip.fromJson(arr.getJSONObject(i));
                                if (t.isArrived()) {
                                    rows.add(t);
                                }
                            }
                        }
                    }
                    runOnUiThread(() -> {
                        mineList.clear();
                        mineList.addAll(rows);
                        mineAdapter.setData(mineList);
                        emptyView.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                        statView.setText("共 " + rows.size() + " 趟已完成的发布记录（含到达时间与实付金额）");
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(HistoryActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    /** 我参与的：发起人已到达（已提醒付款 / 已转账 / 已收款）的申请 */
    private void loadJoin() {
        HttpUtil.get("/api/booking/mine?userId=" + SpUtil.getUserId(this), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(HistoryActivity.this,
                        "加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    List<Booking> rows = new ArrayList<>();
                    if (json.optInt("code", -1) == 200) {
                        JSONArray arr = json.optJSONArray("data");
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                Booking b = Booking.fromJson(arr.getJSONObject(i));
                                // 只有发起人确认到达后才算历史记录
                                if ("accepted".equals(b.getStatus())
                                        && !"unpaid".equals(b.getPayStatus())) {
                                    rows.add(b);
                                }
                            }
                        }
                    }
                    runOnUiThread(() -> {
                        joinList.clear();
                        joinList.addAll(rows);
                        joinAdapter.setData(joinList);
                        emptyView.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                        statView.setText("共 " + rows.size() + " 条已完成的拼车记录（含应付金额与付款状态）");
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(HistoryActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }
}
