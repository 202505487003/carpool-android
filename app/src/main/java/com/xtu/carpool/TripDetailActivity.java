package com.xtu.carpool;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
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
    private TextView tvFullTip;
    private Button btnJoin;
    /** 申请正在提交中：防连点重复申请 */
    private boolean applying = false;
    private Button btnRate;
    private TextView tvOwner;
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
        tvFullTip = findViewById(R.id.tv_full_tip);
        Button btnCopy = findViewById(R.id.btn_copy);
        Button btnCall = findViewById(R.id.btn_call);
        Button btnShare = findViewById(R.id.btn_share);
        btnJoin = findViewById(R.id.btn_join);
        btnRate = findViewById(R.id.btn_rate);
        tvOwner = findViewById(R.id.tv_owner);
        Button btnSos = findViewById(R.id.btn_sos);

        int tripId = getIntent().getIntExtra("tripId", -1);
        loadDetail(tripId);

        btnCopy.setOnClickListener(v -> copyContact());
        btnCall.setOnClickListener(v -> callOwner());
        btnShare.setOnClickListener(v -> shareTrip());
        btnJoin.setOnClickListener(v -> applyJoin());
        btnSos.setOnClickListener(v -> callPolice());
        btnRate.setOnClickListener(v -> openRate());
    }


    /** 提交拼车申请：只有有空位时才发得出去，满员由服务端挡回 */
    private void applyJoin() {
        if (trip == null) {
            return;
        }
        int userId = SpUtil.getUserId(this);
        if (userId <= 0) {
            Toast.makeText(this, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        if (applying) {
            return;
        }
        // 自己发的行程，自己不能报名
        if (trip.getUserId() != null && trip.getUserId() == userId) {
            Toast.makeText(this, "这是你自己发的行程，不能报名", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONObject body = new JSONObject();
        try {
            body.put("tripId", trip.getTripId());
            body.put("userId", userId);
            body.put("contact", SpUtil.getLastPhone(this));
            body.put("tripInfo", trip.getStartPlace() + " → " + trip.getEndPlace()
                    + "  " + trip.getDepartTime());
            body.put("status", "pending");
        } catch (JSONException ignored) {
        }

        applying = true;
        btnJoin.setEnabled(false);
        btnJoin.setText("提交中…");

        HttpUtil.postJson("/api/booking/apply", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    applying = false;
                    btnJoin.setEnabled(true);
                    btnJoin.setText("我要拼车");
                    Toast.makeText(TripDetailActivity.this,
                            "申请失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) != 200) {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> {
                            applying = false;
                            btnJoin.setEnabled(true);
                            btnJoin.setText("我要拼车");
                            Toast.makeText(TripDetailActivity.this, msg, Toast.LENGTH_LONG).show();
                        });
                        return;
                    }
                    runOnUiThread(() -> {
                        btnJoin.setEnabled(false);
                        btnJoin.setText("已申请，等发起人确认");
                        Toast.makeText(TripDetailActivity.this,
                                "申请已提交，发起人确认后即可成行", Toast.LENGTH_LONG).show();
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(TripDetailActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }


    /** 发起人认证 / 信用分 / 我是否成行、是否已评价 */
    private void loadExtra() {
        if (trip == null) {
            return;
        }
        int userId = SpUtil.getUserId(this);
        HttpUtil.get("/api/trip/extra?tripId=" + trip.getTripId() + "&userId=" + userId,
                new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        // 附加信息失败不影响主信息展示
                    }

                    @Override
                    public void onResponse(Call call, Response response) throws IOException {
                        String resp = response.body().string();
                        try {
                            JSONObject json = new JSONObject(resp);
                            JSONObject data = json.optJSONObject("data");
                            if (json.optInt("code", -1) != 200 || data == null) {
                                return;
                            }
                            String stuId = data.optString("ownerStuId");
                            double avg = data.optDouble("creditAvg", 0);
                            int count = data.optInt("creditCount", 0);
                            boolean joined = data.optBoolean("joined", false);
                            boolean reviewed = data.optBoolean("reviewed", false);

                            String ownerText;
                            if (stuId.isEmpty()) {
                                ownerText = "未查到认证信息";
                            } else {
                                ownerText = "湘大 " + maskStuId(stuId) + " · 校内已认证";
                            }
                            if (count > 0) {
                                ownerText = ownerText + " · 信用 " + avg + " 分（" + count + " 条评价）";
                            } else {
                                ownerText = ownerText + " · 暂无评价";
                            }
                            final String ownerFinal = ownerText;
                            final boolean showRate = joined && !reviewed;

                            runOnUiThread(() -> {
                                tvOwner.setText(ownerFinal);
                                btnRate.setVisibility(showRate ? View.VISIBLE : View.GONE);
                            });
                        } catch (JSONException ignored) {
                        }
                    }
                });
    }

    /** 学号脱敏：202505487003 -> 2025***7003 */
    private String maskStuId(String stuId) {
        if (stuId == null || stuId.length() < 8) {
            return stuId == null ? "" : stuId;
        }
        return stuId.substring(0, 4) + "***" + stuId.substring(stuId.length() - 4);
    }

    /** 一键报警：只唤起拨号盘，不会直接拨出，避免误触 */
    private void callPolice() {
        new AlertDialog.Builder(this)
                .setTitle("一键报警")
                .setMessage("将打开拨号盘拨打 110。校园内建议同时联系学校保卫处；本平台只做信息撮合，不参与运输。")
                .setNegativeButton("取消", null)
                .setPositiveButton("拨打 110", (dialog, which) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:110")));
                    } catch (Exception e) {
                        Toast.makeText(this, "没有可用的拨号应用", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    /** 打开评价页，评发起人 */
    private void openRate() {
        if (trip == null) {
            return;
        }
        Intent intent = new Intent(this, RateActivity.class);
        intent.putExtra("tripId", trip.getTripId());
        intent.putExtra("toUserId", trip.getUserId());
        intent.putExtra("toName", "发起人（" + trip.getContact() + "）");
        startActivity(intent);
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
                + "仍需同行人数：" + trip.getSeatLeft() + "\n"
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
                            boolean full = "full".equals(trip.getStatus())
                                    || trip.getSeatLeft() == null
                                    || trip.getSeatLeft() <= 0;
                            tvFullTip.setVisibility(full ? View.VISIBLE : View.GONE);
                            // 有空位才能申请；满了按钮直接锁掉，不再排队候补
                            int seats = trip.getSeatLeft() == null ? 0 : trip.getSeatLeft();
                            boolean isOwner = trip.getUserId() != null
                                    && trip.getUserId() == SpUtil.getUserId(TripDetailActivity.this);
                            if (isOwner) {
                                // 自己发的行程：不给报名入口，避免“自己拼自己”
                                btnJoin.setEnabled(false);
                                btnJoin.setText("这是你自己发的行程");
                            } else {
                                // 有空位才能申请；满了按钮直接锁掉，不再排队候补
                                btnJoin.setEnabled(!full);
                                btnJoin.setText(full ? "已满，暂时不能申请"
                                        : "我要拼车（还需 " + seats + " 人同行）");
                            }
                            boolean dim = full || isOwner;
                            btnJoin.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                                    getColor(dim ? R.color.muted : R.color.primary)));
                            loadExtra();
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
