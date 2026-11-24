package com.xtu.carpool;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.LocUtil;
import com.xtu.carpool.util.SpUtil;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 页面3：发布行程
 * 出发地/目的地为「可输入的下拉框」：预设常用地点可选，也可手动输入任意地点；
 * 出发时间用日期+时间选择器，且不允许早于当前时间；
 * 备注可选填，用于补充说明（如可带行李）。
 * 新增：常用路线一键填入 —— 记住最近 3 条用过的出发地/目的地，点一下就填好。
 */
public class PublishActivity extends AppCompatActivity {

    private static final String[] START_PLACES = {"湘大东门", "湘大南门", "教师公寓"};
    private static final String[] END_PLACES = {"湘潭北站", "湘潭站", "建设路口", "长沙"};

    private AutoCompleteTextView actvStart;
    private AutoCompleteTextView actvEnd;
    private TextView tvDepartTime;
    private EditText seatEt;
    private EditText contactEt;
    private EditText remarkEt;
    private EditText priceMinEt;
    private EditText priceMaxEt;
    private Button btnPickTime;
    private String departTime = "";
    /** 现在就走（即刻拼）：true 时写 mode=instant、经纬度与 15 分钟失效时间 */
    private boolean instantMode = false;
    /** 正在提交：按钮置灰，防止网络慢时连点发出去好几条 */
    private boolean submitting = false;
    private Button btnSubmit;
    private double myLat = 0;
    private double myLng = 0;
    private static final int REQ_LOC = 200;
    /** 是否已经查过信用分，防止低信用账号无限发布 */
    private boolean creditChecked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_publish);

        actvStart = findViewById(R.id.actv_start);
        actvEnd = findViewById(R.id.actv_end);
        tvDepartTime = findViewById(R.id.tv_depart_time);
        seatEt = findViewById(R.id.et_seat);
        contactEt = findViewById(R.id.et_contact);
        remarkEt = findViewById(R.id.et_remark);
        priceMinEt = findViewById(R.id.et_price_min);
        priceMaxEt = findViewById(R.id.et_price_max);
        btnPickTime = findViewById(R.id.btn_pick_time);
        btnSubmit = findViewById(R.id.btn_submit);

        setupAutoComplete(actvStart, START_PLACES);
        setupAutoComplete(actvEnd, END_PLACES);
        renderRecentRoutes();

        btnPickTime.setOnClickListener(v -> showDateTimePicker());
        btnSubmit.setOnClickListener(v -> onSubmit());

        SwitchCompat instantSwitch = findViewById(R.id.switch_instant);
        instantSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> setInstantMode(isChecked));
        if (getIntent().getBooleanExtra("instant", false)) {
            instantSwitch.setChecked(true);
        }
    }

    /** 切到「现在就走」：自动排到 5 分钟后出发、15 分钟内有效，并顺手拿一次定位 */
    private void setInstantMode(boolean on) {
        instantMode = on;
        if (on) {
            Calendar now = Calendar.getInstance();
            now.add(Calendar.MINUTE, 15);
            departTime = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                    .format(now.getTime());
            tvDepartTime.setText("现在就走（15 分钟内出发）");
            btnPickTime.setEnabled(false);
            ensureLocation();
            Toast.makeText(this, "已切换为即刻拼：15 分钟内有效，附近的人能看到你",
                    Toast.LENGTH_SHORT).show();
        } else {
            departTime = "";
            tvDepartTime.setText("");
            btnPickTime.setEnabled(true);
        }
    }

    /** 取一次定位；没有权限就申请，拿不到也允许发布，只是附近页看不到距离 */
    private void ensureLocation() {
        if (!LocUtil.hasPermission(this)) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
            return;
        }
        double[] loc = LocUtil.lastLocation(this);
        if (loc == null) {
            Toast.makeText(this, "还没拿到定位，附近的人可能看不到你；到室外再试一次",
                    Toast.LENGTH_LONG).show();
            return;
        }
        myLat = loc[0];
        myLng = loc[1];
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOC && LocUtil.hasPermission(this)) {
            double[] loc = LocUtil.lastLocation(this);
            if (loc != null) {
                myLat = loc[0];
                myLng = loc[1];
                Toast.makeText(this, "定位已获取，附近的人能看到你", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** 可输入的下拉框：点开显示预设地点，同时允许直接打字 */
    private void setupAutoComplete(AutoCompleteTextView actv, String[] places) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, places);
        actv.setAdapter(adapter);
        actv.setThreshold(0);
        actv.setOnClickListener(v -> actv.showDropDown());
        actv.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                actv.showDropDown();
            }
        });
    }

    /** 渲染「常用路线」按钮，点一下把出发地/目的地填进输入框 */
    private void renderRecentRoutes() {
        LinearLayout wrap = findViewById(R.id.ll_recent_wrap);
        LinearLayout box = findViewById(R.id.ll_recent);
        if (wrap == null || box == null) {
            return;
        }
        box.removeAllViews();
        List<String[]> routes = SpUtil.getRecentRoutes(this);
        if (routes.isEmpty()) {
            wrap.setVisibility(View.GONE);
            return;
        }
        wrap.setVisibility(View.VISIBLE);
        for (String[] route : routes) {
            Button chip = new Button(this);
            chip.setText(route[0] + " → " + route[1]);
            chip.setTextSize(13);
            chip.setAllCaps(false);
            chip.setTextColor(ContextCompat.getColor(this, R.color.primary));
            chip.setBackgroundResource(R.drawable.bg_edit);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
            lp.setMargins(0, 0, dp(8), 0);
            chip.setLayoutParams(lp);
            chip.setPadding(dp(12), 0, dp(12), 0);
            chip.setOnClickListener(v -> {
                actvStart.setText(route[0]);
                actvEnd.setText(route[1]);
                Toast.makeText(this, "已填入上次路线，可直接修改", Toast.LENGTH_SHORT).show();
            });
            box.addView(chip);
        }
    }

    private int dp(int value) {
        return (int) (getResources().getDisplayMetrics().density * value);
    }

    private void showDateTimePicker() {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            int hour = c.get(Calendar.HOUR_OF_DAY);
            int minute = c.get(Calendar.MINUTE);
            new TimePickerDialog(this, (tp, h, m) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, dayOfMonth, h, m);
                departTime = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                        .format(chosen.getTime());
                tvDepartTime.setText(departTime);
            }, hour, minute, true).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void onSubmit() {
        // 防重复：上一次请求还没回来，再点就忽略
        if (submitting) {
            return;
        }
        // 先查一次自己的信用分：低于 3 分且已有 3 条以上评价，就不让发
        if (!creditChecked) {
            creditChecked = true;
            int me = SpUtil.getUserId(this);
            HttpUtil.get("/api/review/credit?userId=" + me, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(PublishActivity.this::onSubmit);
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    String resp = response.body().string();
                    double avg = 0;
                    int count = 0;
                    try {
                        JSONObject json = new JSONObject(resp);
                        JSONObject data = json.optJSONObject("data");
                        if (data != null) {
                            avg = data.optDouble("avg", 0);
                            count = data.optInt("count", 0);
                        }
                    } catch (JSONException ignored) {
                    }
                    final double avgFinal = avg;
                    final int countFinal = count;
                    runOnUiThread(() -> {
                        if (countFinal >= 3 && avgFinal < 3.0) {
                            new androidx.appcompat.app.AlertDialog.Builder(PublishActivity.this)
                                    .setTitle("暂时不能发布")
                                    .setMessage("你的信用分是 " + avgFinal + " 分（共 " + countFinal
                                            + " 条评价），低于 3 分。先跟拼友把行程跑好，信用分回升后即可恢复发布。")
                                    .setPositiveButton("知道了", null)
                                    .show();
                            return;
                        }
                        PublishActivity.this.onSubmit();
                    });
                }
            });
            return;
        }

        String startPlace = actvStart.getText().toString().trim();
        String endPlace = actvEnd.getText().toString().trim();
        String seatStr = seatEt.getText().toString().trim();
        String contact = contactEt.getText().toString().trim();
        String remark = remarkEt.getText().toString().trim();
        double priceMin = parseMoney(priceMinEt.getText().toString().trim());
        double priceMax = parseMoney(priceMaxEt.getText().toString().trim());
        if (priceMin > 0 && priceMax > 0 && priceMin > priceMax) {
            // 填反了自动换过来，不拦着用户
            double tmp = priceMin;
            priceMin = priceMax;
            priceMax = tmp;
        }

        if (TextUtils.isEmpty(startPlace)) {
            Toast.makeText(this, "请选择或填写出发地", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(endPlace)) {
            Toast.makeText(this, "请选择或填写目的地", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(departTime)) {
            Toast.makeText(this, "请选择出发时间", Toast.LENGTH_SHORT).show();
            return;
        }
        // 出发时间不能早于当前时间，否则发布即过期
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        try {
            if (fmt.parse(departTime).getTime() <= System.currentTimeMillis()) {
                Toast.makeText(this, "出发时间不能早于当前时间，请重新选择", Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (ParseException ignored) {
        }
        int seatLeft;
        try {
            seatLeft = Integer.parseInt(seatStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "仍需同行人数必须填写数字", Toast.LENGTH_SHORT).show();
            return;
        }
        if (seatLeft <= 0) {
            Toast.makeText(this, "仍需同行人数必须大于 0", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(contact)) {
            Toast.makeText(this, "请填写联系方式", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("userId", SpUtil.getUserId(this));
            body.put("startPlace", startPlace);
            body.put("endPlace", endPlace);
            body.put("departTime", departTime);
            body.put("seatLeft", seatLeft);
            body.put("contact", contact);
            body.put("remark", remark);
            if (priceMin > 0) {
                body.put("priceMin", priceMin);
            }
            if (priceMax > 0) {
                body.put("priceMax", priceMax);
            }
            if (instantMode) {
                body.put("mode", "instant");
                body.put("lat", myLat);
                body.put("lng", myLng);
                // 15 分钟有效期：超过这个时间，附近页不再展示
                body.put("expireAt", OffsetDateTime.now().plusMinutes(15)
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            } else {
                body.put("mode", "normal");
            }
        } catch (JSONException ignored) {
        }

        submitting = true;
        btnSubmit.setEnabled(false);
        btnSubmit.setText("发布中…");

        HttpUtil.postJson("/api/trip/publish", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    releaseSubmit();
                    Toast.makeText(PublishActivity.this,
                            "发布失败：" + e.getMessage() + "，请检查网络后重试", Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) == 200) {
                        runOnUiThread(() -> {
                            // 发布成功才记常用路线，避免填错的路线被记住
                            SpUtil.saveRecentRoute(PublishActivity.this, startPlace, endPlace);
                            Toast.makeText(PublishActivity.this,
                                    instantMode ? "已发出：即刻拼 15 分钟内有效，去「附近」看看" : "发布成功",
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    } else {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> {
                            releaseSubmit();
                            Toast.makeText(PublishActivity.this, msg, Toast.LENGTH_SHORT).show();
                        });
                    }
                } catch (JSONException e) {
                    runOnUiThread(() -> {
                        releaseSubmit();
                        Toast.makeText(PublishActivity.this,
                                "数据解析失败", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    /** 价格输入容错：填不出数字就当没填 */
    private static double parseMoney(String s) {
        if (s.isEmpty()) {
            return 0;
        }
        try {
            double v = Double.parseDouble(s);
            return v > 0 ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 没发成功才把按钮恢复，发成功就直接关页面，不会重复 */
    private void releaseSubmit() {
        submitting = false;
        if (btnSubmit != null) {
            btnSubmit.setEnabled(true);
            btnSubmit.setText("提交发布");
        }
    }
}
