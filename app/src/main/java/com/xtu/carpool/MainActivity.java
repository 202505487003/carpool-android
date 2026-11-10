package com.xtu.carpool;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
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
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 页面2：首页
 * 展示全部有效行程；顶部搜索框按出发地/目的地筛选；
 * 筛选条支持「全部 / 今天出发 / 明天出发 / 还有空位」四种；
 * 已出发的行程客户端直接不显示，避免云端清理滞后让人看到过期信息；
 * 支持下拉刷新与空列表引导。
 */
public class MainActivity extends AppCompatActivity {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_TODAY = 1;
    private static final int FILTER_TOMORROW = 2;
    private static final int FILTER_AVAILABLE = 3;

    private TripAdapter adapter;
    private final List<Trip> allTrips = new ArrayList<>();
    private EditText searchEt;
    private SwipeRefreshLayout refreshLayout;
    private TextView emptyView;
    private TextView[] chips;
    private int filter = FILTER_ALL;

    private final SimpleDateFormat fullFmt =
            new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
    private final SimpleDateFormat dateFmt =
            new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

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

        refreshLayout = findViewById(R.id.srl_refresh);
        emptyView = findViewById(R.id.tv_empty);
        refreshLayout.setColorSchemeResources(R.color.primary);
        refreshLayout.setOnRefreshListener(this::loadTripList);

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

        setupFilters();

        Button publishBtn = findViewById(R.id.btn_publish);
        publishBtn.setOnClickListener(v -> startActivity(new Intent(this, PublishActivity.class)));

        Button mineBtn = findViewById(R.id.btn_mine);
        mineBtn.setOnClickListener(v -> startActivity(new Intent(this, MineActivity.class)));
    }

    /** 筛选条：四个 chip，点中的那个变蓝底白字 */
    private void setupFilters() {
        chips = new TextView[]{
                findViewById(R.id.chip_all),
                findViewById(R.id.chip_today),
                findViewById(R.id.chip_tomorrow),
                findViewById(R.id.chip_avail)
        };
        for (int i = 0; i < chips.length; i++) {
            final int target = i;
            chips[i].setOnClickListener(v -> {
                filter = target;
                paintChips();
                applyFilter(searchEt.getText().toString());
            });
        }
        paintChips();
    }

    private void paintChips() {
        if (chips == null) {
            return;
        }
        for (int i = 0; i < chips.length; i++) {
            boolean on = i == filter;
            chips[i].setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip);
            chips[i].setTextColor(on
                    ? Color.WHITE
                    : ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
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

    /** 出发时间是否还没到；解析不出来当作未过期，宁可显示也不误删 */
    private boolean isUpcoming(Trip t) {
        if (t.getDepartTime() == null || t.getDepartTime().isEmpty()) {
            return true;
        }
        try {
            Date d = fullFmt.parse(t.getDepartTime());
            return d != null && d.getTime() > System.currentTimeMillis();
        } catch (ParseException e) {
            return true;
        }
    }

    private String dateOf(Trip t) {
        if (t.getDepartTime() == null) {
            return "";
        }
        try {
            Date d = fullFmt.parse(t.getDepartTime());
            return d == null ? "" : dateFmt.format(d);
        } catch (ParseException e) {
            return "";
        }
    }

    private String todayText() {
        return dateFmt.format(new Date());
    }

    private String tomorrowText() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, 1);
        return dateFmt.format(c.getTime());
    }

    private boolean matchFilter(Trip t) {
        switch (filter) {
            case FILTER_TODAY:
                return todayText().equals(dateOf(t));
            case FILTER_TOMORROW:
                return tomorrowText().equals(dateOf(t));
            case FILTER_AVAILABLE:
                return !"full".equals(t.getStatus())
                        && t.getSeatLeft() != null
                        && t.getSeatLeft() > 0;
            default:
                return true;
        }
    }

    /** 关键字 + 筛选 + 未过期，三层过滤后交给列表 */
    private void applyFilter(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        List<Trip> out = new ArrayList<>();
        int expired = 0;
        for (Trip t : allTrips) {
            if (!isUpcoming(t)) {
                expired++;
                continue;
            }
            if (!kw.isEmpty()
                    && !(t.getStartPlace() != null && t.getStartPlace().contains(kw))
                    && !(t.getEndPlace() != null && t.getEndPlace().contains(kw))) {
                continue;
            }
            if (matchFilter(t)) {
                out.add(t);
            }
        }
        adapter.setData(out);

        if (emptyView == null) {
            return;
        }
        if (!out.isEmpty()) {
            emptyView.setVisibility(View.GONE);
            return;
        }
        emptyView.setVisibility(View.VISIBLE);
        if (!kw.isEmpty()) {
            emptyView.setText("没有匹配的行程\n换个关键词，或下拉刷新试试");
        } else if (filter != FILTER_ALL) {
            emptyView.setText("这个筛选下没有行程\n点「全部」看看别的，或下拉刷新");
        } else if (expired > 0) {
            emptyView.setText("列表里的行程都已经出发了\n下拉刷新试试，或自己发一条");
        } else {
            emptyView.setText("还没有行程\n点右上角「发布行程」发一条");
        }
    }
}
