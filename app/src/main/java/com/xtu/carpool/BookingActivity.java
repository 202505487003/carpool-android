package com.xtu.carpool;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.adapter.BookingAdapter;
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

/**
 * 页面6：拼车申请（车主侧）
 * 列出自己所有行程上的申请与候补，支持同意 / 拒绝 / 移除；
 * 移除一个已同意的乘客会释放座位，并自动把候补第一位补上。
 */
public class BookingActivity extends AppCompatActivity {

    private BookingAdapter adapter;
    private final List<Booking> list = new ArrayList<>();
    private TextView emptyView;
    private TextView hintView;
    private String tripIds = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking);

        if (SpUtil.getUserId(this) <= 0) {
            finish();
            return;
        }

        tripIds = getIntent().getStringExtra("tripIds");
        if (tripIds == null) {
            tripIds = "";
        }

        emptyView = findViewById(R.id.tv_booking_empty);
        hintView = findViewById(R.id.tv_booking_hint);

        RecyclerView recyclerView = findViewById(R.id.rv_booking);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookingAdapter(this);
        adapter.setData(list);
        adapter.setOnHandleListener(this::handle);
        adapter.setOnRateListener(booking -> {
            Intent intent = new Intent(this, RateActivity.class);
            intent.putExtra("tripId", booking.getTripId());
            intent.putExtra("toUserId", booking.getUserId());
            intent.putExtra("toName", booking.getContact());
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (tripIds.isEmpty()) {
            showEmpty(true);
            return;
        }
        HttpUtil.get("/api/booking/byTrips?tripIds=" + tripIds, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(BookingActivity.this,
                        "加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    List<Booking> rows = new ArrayList<>();
                    if (json.optInt("code", -1) == 200) {
                        JSONArray arr = json.getJSONArray("data");
                        for (int i = 0; i < arr.length(); i++) {
                            rows.add(Booking.fromJson(arr.getJSONObject(i)));
                        }
                    }
                    List<Booking> finalRows = rows;
                    runOnUiThread(() -> {
                        list.clear();
                        list.addAll(finalRows);
                        adapter.setData(list);
                        int waiting = 0;
                        int pending = 0;
                        for (Booking b : list) {
                            if ("waiting".equals(b.getStatus())) {
                                waiting++;
                            } else if ("pending".equals(b.getStatus())) {
                                pending++;
                            }
                        }
                        hintView.setText("待确认 " + pending + " · 候补 " + waiting);
                        showEmpty(list.isEmpty());
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(BookingActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private void showEmpty(boolean empty) {
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void handle(Booking booking, String action) {
        JSONObject body = new JSONObject();
        try {
            body.put("bookingId", booking.getBookingId());
            body.put("action", action);
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/booking/handle", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(BookingActivity.this,
                        "操作失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) != 200) {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(BookingActivity.this,
                                msg, Toast.LENGTH_LONG).show());
                        return;
                    }
                    JSONObject data = json.optJSONObject("data");
                    String promoted = data == null ? "" : data.optString("promoted", "");
                    runOnUiThread(() -> {
                        String base;
                        if ("accept".equals(action)) {
                            base = "已同意，座位已占上";
                        } else if ("reject".equals(action)) {
                            base = "已拒绝这条申请";
                        } else {
                            base = "已移除该乘客";
                        }
                        if (!promoted.isEmpty() && !"null".equals(promoted)) {
                            base = base + "；候补第一位已自动递补（" + promoted + "）";
                        }
                        Toast.makeText(BookingActivity.this, base, Toast.LENGTH_LONG).show();
                        load();
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(BookingActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }
}
