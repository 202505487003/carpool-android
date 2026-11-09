package com.xtu.carpool;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.xtu.carpool.model.Trip;
import com.xtu.carpool.net.HttpUtil;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 页面4：行程详情
 * 展示单条行程全部信息（含备注），点击【复制联系方式】调用系统剪贴板。
 */
public class TripDetailActivity extends AppCompatActivity {

    private TextView tvStart;
    private TextView tvEnd;
    private TextView tvTime;
    private TextView tvSeat;
    private TextView tvContact;
    private TextView tvRemark;
    private TextView tvStatus;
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
        Button btnCopy = findViewById(R.id.btn_copy);

        int tripId = getIntent().getIntExtra("tripId", -1);
        loadDetail(tripId);

        btnCopy.setOnClickListener(v -> {
            if (trip == null || trip.getContact() == null) {
                return;
            }
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("contact", trip.getContact()));
            Toast.makeText(this, "联系方式已复制", Toast.LENGTH_SHORT).show();
        });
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
                            tvTime.setText(trip.getDepartTime());
                            tvSeat.setText(String.valueOf(trip.getSeatLeft()));
                            tvContact.setText(trip.getContact());
                            String remark = trip.getRemark();
                            tvRemark.setText(remark == null || remark.isEmpty() ? "无" : remark);
                            tvStatus.setText("full".equals(trip.getStatus()) ? "已满" : "正常");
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
