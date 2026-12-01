package com.xtu.carpool;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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
import com.xtu.carpool.model.Booking;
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
    /** 本次打开首页已经弹过缴费提示，避免来回切页反复弹 */
    private boolean payPromptShown = false;
    private final List<Trip> allTrips = new ArrayList<>();
    private EditText searchEt;
    private SwipeRefreshLayout refreshLayout;
    private TextView emptyView;
    private TextView[] chips;
    private int filter = FILTER_ALL;
    private TextView timePickView;
    private TextView timeClearView;
    /** 想几点走：0 表示不限制，否则是该时间的时间戳 */
    private long targetMillis = 0;
    /** 允许的偏差：前后各 1 小时 */
    private static final long TIME_WINDOW = 60L * 60L * 1000L;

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
        setupTimeFilter();

        Button publishBtn = findViewById(R.id.btn_publish);
        publishBtn.setOnClickListener(v -> startActivity(new Intent(this, PublishActivity.class)));

        TextView nearbyChip = findViewById(R.id.chip_nearby);
        nearbyChip.setOnClickListener(v -> startActivity(new Intent(this, NearbyActivity.class)));

        Button mineBtn = findViewById(R.id.btn_mine);
        mineBtn.setOnClickListener(v -> startActivity(new Intent(this, MineActivity.class)));
    }

    /** 筛选条：四个 chip，点中的那个变蓝底白字 */
    private void setupFilters() {
        chips = new TextView[]{
                findViewById(R.id.chip_all),
                findViewById(R.id.chip_today),
                findViewById(R.id.chip_tomorrow)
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


    /** 时间筛选：选一个目标出发时间，只看前后 1 小时内的车 */
    private void setupTimeFilter() {
        timePickView = findViewById(R.id.tv_time_pick);
        timeClearView = findViewById(R.id.tv_time_clear);
        if (timePickView == null) {
            return;
        }
        timePickView.setOnClickListener(v -> pickTargetTime());
        timeClearView.setOnClickListener(v -> {
            targetMillis = 0;
            renderTimeFilter();
            applyFilter(searchEt.getText().toString());
        });
    }

    private void pickTargetTime() {
        Calendar now = Calendar.getInstance();
        Calendar init = Calendar.getInstance();
        if (targetMillis > 0) {
            init.setTimeInMillis(targetMillis);
        }
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(year, month, dayOfMonth);
            new TimePickerDialog(this, (tp, hour, minute) -> {
                Calendar finalTime = Calendar.getInstance();
                finalTime.set(year, month, dayOfMonth, hour, minute, 0);
                finalTime.set(Calendar.MILLISECOND, 0);
                if (finalTime.getTimeInMillis() < System.currentTimeMillis()) {
                    Toast.makeText(this, "这个时间已经过了，换一个更晚的", Toast.LENGTH_SHORT).show();
                    return;
                }
                targetMillis = finalTime.getTimeInMillis();
                // 时间和「今天/明天」类筛选一起用容易互相抵消，选时间时自动回到「全部」
                filter = FILTER_ALL;
                paintChips();
                renderTimeFilter();
                applyFilter(searchEt.getText().toString());
            }, init.get(Calendar.HOUR_OF_DAY), init.get(Calendar.MINUTE), true).show();
        }, init.get(Calendar.YEAR), init.get(Calendar.MONTH), init.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void renderTimeFilter() {
        if (timePickView == null) {
            return;
        }
        if (targetMillis <= 0) {
            timePickView.setText("固定时间走：点这里选出发时间");
            timePickView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            timePickView.setBackgroundResource(R.drawable.bg_chip);
            if (timeClearView != null) {
                timeClearView.setVisibility(View.GONE);
            }
            return;
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(targetMillis);
        String text = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(c.getTime());
        timePickView.setText("只看 " + text + " 前后 1 小时的车");
        timePickView.setTextColor(Color.WHITE);
        timePickView.setBackgroundResource(R.drawable.bg_chip_on);
        if (timeClearView != null) {
            timeClearView.setVisibility(View.VISIBLE);
        }
    }

    /** 与目标时间的差值（毫秒，绝对值）；解析失败返回 -1 */
    private long diffToTarget(Trip t) {
        if (t.getDepartTime() == null) {
            return -1;
        }
        try {
            Date d = fullFmt.parse(t.getDepartTime());
            if (d == null) {
                return -1;
            }
            return Math.abs(d.getTime() - targetMillis);
        } catch (ParseException e) {
            return -1;
        }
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

    private long diffOf(Trip t, long target) {
        if (t.getDepartTime() == null) {
            return Long.MAX_VALUE;
        }
        try {
            Date d = fullFmt.parse(t.getDepartTime());
            return d == null ? Long.MAX_VALUE : Math.abs(d.getTime() - target);
        } catch (ParseException e) {
            return Long.MAX_VALUE;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTripList();
        // 乘客端：一进首页就把「要付多少钱」摆到眼前，不用自己点进「我拼的车」
        checkPendingPay();
    }

    /** 查我作为乘客、被发起人提醒过付款的申请，有就弹出金额提示 */
    private void checkPendingPay() {
        if (payPromptShown) {
            return;
        }
        int userId = SpUtil.getUserId(this);
        if (userId <= 0) {
            return;
        }
        HttpUtil.get("/api/booking/mine?userId=" + userId, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                // 网络不通就安静跳过，不影响首页加载
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) != 200) {
                        return;
                    }
                    JSONArray arr = json.getJSONArray("data");
                    List<Booking> need = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        Booking b = Booking.fromJson(arr.getJSONObject(i));
                        if ("accepted".equals(b.getStatus())
                                && "reminded".equals(b.getPayStatus())
                                && b.getPayAmount() > 0) {
                            need.add(b);
                        }
                    }
                    if (need.isEmpty()) {
                        return;
                    }
                    runOnUiThread(() -> {
                        payPromptShown = true;
                        showPayDialog(need);
                    });
                } catch (JSONException ignored) {
                }
            }
        });
    }

    private void showPayDialog(List<Booking> list) {
        StringBuilder sb = new StringBuilder();
        for (Booking b : list) {
            sb.append(b.getTripInfo()).append("  需付 ")
                    .append(amountText(b.getPayAmount())).append(" 元\n");
        }
        sb.append("\n钱线下转给发起人（微信 / 支付宝都行），转完点下面的按钮，发起人确认收款就结清。");
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(list.size() == 1 ? "发起人提醒你付车费" : "有 " + list.size() + " 笔车费待付")
                .setMessage(sb.toString())
                .setNegativeButton("稍后再说", null);
        if (list.size() == 1) {
            Booking only = list.get(0);
            builder.setPositiveButton("我已转账", (d, w) -> declarePaid(only.getBookingId()));
        } else {
            builder.setPositiveButton("去「我拼的车」", (d, w) ->
                    startActivity(new Intent(this, MyJoinActivity.class)));
        }
        builder.show();
    }

    /** 乘客自报已转账：只记账，钱不经过 APP */
    private void declarePaid(int bookingId) {
        try {
            JSONObject body = new JSONObject();
            body.put("bookingId", bookingId);
            body.put("payStatus", "declared");
            HttpUtil.postJson("/api/booking/payStatus", body.toString(), new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this,
                            "提交失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    String resp = response.body().string();
                    String msg = "已标记为已转账，等发起人确认";
                    try {
                        JSONObject json = new JSONObject(resp);
                        if (!json.optString("msg").isEmpty()) {
                            msg = json.optString("msg");
                        }
                    } catch (JSONException ignored) {
                    }
                    final String m = msg;
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, m, Toast.LENGTH_LONG).show());
                }
            });
        } catch (JSONException ignored) {
        }
    }

    private String amountText(double v) {
        if (v == Math.floor(v)) {
            return String.valueOf((long) v);
        }
        return String.format(Locale.CHINA, "%.1f", v);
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

    /** 这趟是不是已经满了：状态 full 或座位数 <= 0 都算 */
    private boolean isFull(Trip t) {
        return "full".equals(t.getStatus())
                || t.getSeatLeft() == null
                || t.getSeatLeft() <= 0;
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
        int fullHidden = 0;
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
            // 满员（或座位填成 0）的行程首页直接不显示，不用乘客再去猜
            if (isFull(t)) {
                fullHidden++;
                continue;
            }
            if (targetMillis > 0) {
                long diff = diffToTarget(t);
                if (diff < 0 || diff > TIME_WINDOW) {
                    continue;
                }
            }
            if (matchFilter(t)) {
                out.add(t);
            }
        }
        if (targetMillis > 0) {
            final long target = targetMillis;
            out.sort((a, b) -> Long.compare(diffOf(a, target), diffOf(b, target)));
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
        if (targetMillis > 0) {
            emptyView.setText("这个时间前后 1 小时没有车\n换个时间，或者自己按这个时间发一条");
            return;
        }
        if (!kw.isEmpty()) {
            emptyView.setText("没有匹配的行程\n换个关键词，或下拉刷新试试");
        } else if (filter != FILTER_ALL) {
            emptyView.setText("这个筛选下没有行程\n点「全部」看看别的，或下拉刷新");
        } else if (fullHidden > 0) {
            emptyView.setText("这些车都满员了，暂时没位置\n下拉刷新看看，或自己发一条");
        } else if (expired > 0) {
            emptyView.setText("列表里的行程都已经出发了\n下拉刷新试试，或自己发一条");
        } else {
            emptyView.setText("还没有行程\n点右上角「发布行程」发一条");
        }
    }
}
