package com.xtu.carpool;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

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
 * 页面2：首页
 * 展示全部有效行程列表（后端已过滤过期与已删除、按出发时间排序）；
 * 顶部搜索框按出发地/目的地关键字本地筛选；
 * 支持下拉刷新；列表为空时给出引导文案；
 * 点击条目跳详情；【发布行程】【我的】按钮跳对应页面。
 */
public class MainActivity extends AppCompatActivity {

    private TripAdapter adapter;
    /** 后端返回的完整列表 */
    private final List<Trip> allTrips = new ArrayList<>();
    private EditText searchEt;
    private SwipeRefreshLayout refreshLayout;
    private TextView emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 未登录跳转登录页
        if (SpUtil.getUserId(this) <= 0) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        RecyclerView recyclerView = findViewById(R.id.rv_trip_list);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        adapter = new TripAdapter(this);
        adapter.setData(new ArrayList<>());
        adapter.setOnItemClickListener(trip -> {
            Intent intent = new Intent(MainActivity.this, TripDetailActivity.class);
            intent.putExtra("tripId", trip.getTripId());
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);

        // 下拉刷新
        refreshLayout = findViewById(R.id.srl_refresh);
        emptyView = findViewById(R.id.tv_empty);
        refreshLayout.setColorSchemeResources(R.color.primary);
        refreshLayout.setOnRefreshListener(this::loadTripList);

        // 搜索框：按出发地/目的地本地筛选
        searchEt = findViewById(R.id.et_search);
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter(s == null ? "" : s.toString());
            }
        });

        Button publishBtn = findViewById(R.id.btn_publish);
        publishBtn.setOnClickListener(v -> startActivity(new Intent(this, PublishActivity.class)));

        Button mineBtn = findViewById(R.id.btn_mine);
        mineBtn.setOnClickListener(v -> startActivity(new Intent(this, MineActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 每次回到首页刷新列表（发布新行程后返回能立即看到）
        loadTripList();
    }

    private void loadTripList() {
        HttpUtil.get("/api/trip/list", new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    stopRefresh();
                    Toast.makeText(MainActivity.this,
                            "加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                });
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
                        allTrips.clear();
                        allTrips.addAll(finalList);
                        applyFilter(searchEt.getText().toString());
                        stopRefresh();
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> {
                        stopRefresh();
                        Toast.makeText(MainActivity.this,
                                "数据解析失败", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void stopRefresh() {
        if (refreshLayout != null && refreshLayout.isRefreshing()) {
            refreshLayout.setRefreshing(false);
        }
    }

    /** 按关键字过滤：出发地或目的地包含关键字即保留；顺带维护空列表引导 */
    private void applyFilter(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        List<Trip> out = new ArrayList<>();
        for (Trip t : allTrips) {
            if (kw.isEmpty()
                    || (t.getStartPlace() != null && t.getStartPlace().contains(kw))
                    || (t.getEndPlace() != null && t.getEndPlace().contains(kw))) {
                out.add(t);
            }
        }
        adapter.setData(out);

        if (emptyView == null) {
            return;
        }
        if (out.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            emptyView.setText(allTrips.isEmpty()
                    ? "还没有行程\n点右上角「发布行程」发一条"
                    : "没有匹配的行程\n换个关键词，或下拉刷新试试");
        } else {
            emptyView.setVisibility(View.GONE);
        }
    }
}
