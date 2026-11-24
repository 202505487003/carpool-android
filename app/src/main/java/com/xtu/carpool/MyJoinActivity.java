package com.xtu.carpool;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.adapter.MyJoinAdapter;
import com.xtu.carpool.model.Booking;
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

/** 我拼的车：乘客侧看自己申请过的行程，被提醒后点「我已转账」 */
public class MyJoinActivity extends AppCompatActivity {

    private MyJoinAdapter adapter;
    private final List<Booking> list = new ArrayList<>();
    private TextView emptyView;
    private boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_join);

        if (SpUtil.getUserId(this) <= 0) {
            finish();
            return;
        }

        emptyView = findViewById(R.id.tv_mj_empty);
        findViewById(R.id.tv_mj_back).setOnClickListener(v -> finish());

        RecyclerView recyclerView = findViewById(R.id.rv_my_join);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MyJoinAdapter(this);
        adapter.setData(list);
        adapter.setOnPayListener(this::markPaid);
        recyclerView.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        HttpUtil.get("/api/booking/mine?userId=" + SpUtil.getUserId(this), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(MyJoinActivity.this,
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
                                rows.add(Booking.fromJson(arr.getJSONObject(i)));
                            }
                        }
                    }
                    runOnUiThread(() -> {
                        list.clear();
                        list.addAll(rows);
                        adapter.setData(list);
                        emptyView.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(MyJoinActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    /** 乘客点「我已转账」：只标记，钱是线下转的 */
    private void markPaid(Booking booking) {
        if (busy) {
            return;
        }
        busy = true;
        JSONObject body = new JSONObject();
        try {
            body.put("bookingId", booking.getBookingId());
            body.put("payStatus", "declared");
        } catch (JSONException ignored) {
        }
        HttpUtil.postJson("/api/booking/payStatus", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                busy = false;
                runOnUiThread(() -> Toast.makeText(MyJoinActivity.this,
                        "标记失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                String msg = "";
                boolean succ = false;
                try {
                    JSONObject json = new JSONObject(resp);
                    msg = json.optString("msg");
                    succ = json.optInt("code", -1) == 200;
                } catch (JSONException ignored) {
                }
                final String fmsg = msg;
                final boolean fsucc = succ;
                busy = false;
                runOnUiThread(() -> {
                    Toast.makeText(MyJoinActivity.this,
                            fmsg.isEmpty() ? "操作完成" : fmsg, Toast.LENGTH_LONG).show();
                    if (fsucc) {
                        load();
                    }
                });
            }
        });
    }
}
