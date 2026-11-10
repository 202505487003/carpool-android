package com.xtu.carpool;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.xtu.carpool.model.Trip;
import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.SpUtil;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 页面4：行程详情
 * 展示单条行程全部信息（含备注）；
 * 三个操作：拨打电话（不是手机号时自动复制）、分享行程、复制联系方式。
 */
public class TripDetailActivity extends AppCompatActivity {

    private TextView tvStart;
    private TextView tvEnd;
    private TextView tvTime;
    private TextView tvSeat;
    private TextView tvContact;
    private TextView tvRemark;
    private TextView tvStatus;
    private TextView tvFullTip;
    private Button btnJoin;
    private Trip trip;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trip_detail);

        tvStart = findViewById(R.id.tv_start);
        tvEnd = findViewById(R.id.tv_end);
        tvTime = findViewById(R.id.tv_time);
        tvSeat = findViewById(R.id.tv_seat);
        tvContact = findViewById(R.id.tv_contact);
        tvRemark = findViewById(R.id.tv_remark);
        tvStatus = findViewById(R.id.tv_status);
        tvFullTip = findViewById(R.id.tv_full_tip);
        Button btnCopy = findViewById(R.id.btn_copy);
        Button btnCall = findViewById(R.id.btn_call);
        Button btnShare = findViewById(R.id.btn_share);
        btnJoin = findViewById(R.id.btn_join);

        int tripId = getIntent().getIntExtra("tripId", -1);
        loadDetail(tripId);

        btnCopy.setOnClickListener(v -> copyContact());
        btnCall.setOnClickListener(v -> callOwner());
        btnShare.setOnClickListener(v -> shareTrip());
        btnJoin.setOnClickListener(v -> applyJoin());
    }


    /** 提交拼车申请：有空位走 pending，已满走 waiting 进入候补队列 */
    private void applyJoin() {
        if (trip == null) {
            return;
        }
        int userId = SpUtil.getUserId(this);
        if (userId <= 0) {
            Toast.makeText(this, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean waiting = "full".equals(trip.getStatus())
                || trip.getSeatLeft() == null
                || trip.getSeatLeft() <= 0;

        JSONObject body = new JSONObject();
        try {
            body.put("tripId", trip.getTripId());
            body.put("userId", userId);
            body.put("contact", SpUtil.getLastPhone(this));
            body.put("tripInfo", trip.getStartPlace() + " → " + trip.getEndPlace()
                    + "  " + trip.getDepartTime());
            body.put("status", waiting ? "waiting" : "pending");
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/booking/apply", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(TripDetailActivity.this,
                        "申请失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) != 200) {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(TripDetailActivity.this,
                                msg, Toast.LENGTH_LONG).show());
                        return;
                    }
                    runOnUiThread(() -> {
                        btnJoin.setEnabled(false);
                        btnJoin.setText(waiting ? "已排队候补，耐心等一等" : "已申请，等车主确认");
                        Toast.makeText(TripDetailActivity.this,
                                waiting ? "已进入候补队列，有人退出会优先补给你"
                                        : "申请已提交，车主确认后即可成行",
                                Toast.LENGTH_LONG).show();
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(TripDetailActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private void copyContact() {
        if (trip == null || trip.getContact() == null) {
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("contact", trip.getContact()));
        Toast.makeText(this, "联系方式已复制", Toast.LENGTH_SHORT).show();
    }

    /** 拨号：只提取数字，够长才唤起拨号盘；微信之类先复制再提示 */
    private void callOwner() {
        if (trip == null) {
            return;
        }
        String contact = trip.getContact() == null ? "" : trip.getContact().trim();
        String digits = contact.replaceAll("[^0-9]", "");
        if (digits.length() < 7) {
            copyContact();
            Toast.makeText(this, "该联系方式不是手机号，已复制到剪贴板", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits));
        startActivity(intent);
    }

    /** 分享：把行程信息拼成一段文字，走系统分享面板（微信 / QQ 都在里面） */
    private void shareTrip() {
        if (trip == null) {
            return;
        }
        String text = "【湘大同行·校园拼车】\n"
                + trip.getStartPlace() + " → " + trip.getEndPlace() + "\n"
                + "出发时间：" + trip.getDepartTime() + "\n"
                + "剩余座位：" + trip.getSeatLeft() + "\n"
                + "联系方式：" + trip.getContact()
                + (trip.getRemark() == null || trip.getRemark().isEmpty()
                ? "" : "\n备注：" + trip.getRemark())
                + "\n（由湘大同行校园拼车平台生成，费用线下 AA）";
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "湘大同行 · 拼车行程");
        send.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, "分享行程"));
    }

    private void loadDetail(int tripId) {
        HttpUtil.get("/api/trip/" + tripId, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(TripDetailActivity.this,
                        "加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) == 200) {
                        trip = Trip.fromJson(json.getJSONObject("data"));
                        runOnUiThread(() -> {
                            tvStart.setText(trip.getStartPlace());
                            tvEnd.setText(trip.getEndPlace());
                            String left = trip.getCountdownText();
                            tvTime.setText(left.isEmpty()
                                    ? trip.getDepartTime()
                                    : trip.getDepartTime() + "（" + left + "）");
                            tvSeat.setText(String.valueOf(trip.getSeatLeft()));
                            tvContact.setText(trip.getContact());
                            String remark = trip.getRemark();
                            tvRemark.setText(remark == null || remark.isEmpty() ? "无" : remark);
                            tvStatus.setText("full".equals(trip.getStatus()) ? "已满" : "正常");
                            boolean full = "full".equals(trip.getStatus())
                                    || trip.getSeatLeft() == null
                                    || trip.getSeatLeft() <= 0;
                            tvFullTip.setVisibility(full ? View.VISIBLE : View.GONE);
                            // 满了只能排队候补，有空位才是正常申请
                            boolean waiting = full;
                            btnJoin.setEnabled(true);
                            int seats = trip.getSeatLeft() == null ? 0 : trip.getSeatLeft();
                            btnJoin.setText(waiting ? "排队候补"
                                    : "我要拼车（还剩 " + seats + " 个位）");
                            btnJoin.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                                    getColor(waiting ? R.color.accent : R.color.primary)));
                        });
                    } else {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(TripDetailActivity.this, msg,
                                Toast.LENGTH_SHORT).show());
                    }
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(TripDetailActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }
}
