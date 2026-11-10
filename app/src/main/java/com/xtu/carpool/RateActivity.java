package com.xtu.carpool;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.SpUtil;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 页面7：评价
 * 1~5 星 + 快捷标签 + 一段文字，一次行程对一个人只能评一次。
 */
public class RateActivity extends AppCompatActivity {

    private RatingBar ratingBar;
    private TextView scoreText;
    private EditText contentEt;
    private CheckBox cbOnTime;
    private CheckBox cbAttitude;
    private CheckBox cbClean;
    private CheckBox cbSafe;

    private int tripId;
    private int toUserId;
    private String toName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rate);

        tripId = getIntent().getIntExtra("tripId", -1);
        toUserId = getIntent().getIntExtra("toUserId", -1);
        toName = getIntent().getStringExtra("toName");
        if (toName == null || toName.isEmpty()) {
            toName = "对方";
        }

        TextView targetView = findViewById(R.id.tv_rate_target);
        targetView.setText("评价对象：" + toName);

        ratingBar = findViewById(R.id.rb_score);
        scoreText = findViewById(R.id.tv_score_value);
        contentEt = findViewById(R.id.et_rate_content);
        cbOnTime = findViewById(R.id.cb_ontime);
        cbAttitude = findViewById(R.id.cb_attitude);
        cbClean = findViewById(R.id.cb_clean);
        cbSafe = findViewById(R.id.cb_safe);

        ratingBar.setOnRatingBarChangeListener((bar, rating, fromUser) ->
                scoreText.setText("当前打分：" + (int) rating + " 星"));
        scoreText.setText("当前打分：" + (int) ratingBar.getRating() + " 星");

        Button submitBtn = findViewById(R.id.btn_rate_submit);
        submitBtn.setOnClickListener(v -> submit());
    }

    private void submit() {
        int userId = SpUtil.getUserId(this);
        if (userId <= 0 || tripId <= 0 || toUserId <= 0) {
            Toast.makeText(this, "评价信息不完整，请返回重试", Toast.LENGTH_SHORT).show();
            return;
        }
        int score = (int) ratingBar.getRating();
        if (score < 1) {
            Toast.makeText(this, "请先给个星级", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder tags = new StringBuilder();
        if (cbOnTime.isChecked()) {
            tags.append("守时 ");
        }
        if (cbAttitude.isChecked()) {
            tags.append("态度好 ");
        }
        if (cbClean.isChecked()) {
            tags.append("车内整洁 ");
        }
        if (cbSafe.isChecked()) {
            tags.append("开得稳 ");
        }
        String content = contentEt.getText().toString().trim();

        JSONObject body = new JSONObject();
        try {
            body.put("tripId", tripId);
            body.put("fromUserId", userId);
            body.put("toUserId", toUserId);
            body.put("score", score);
            body.put("tags", tags.toString().trim());
            body.put("content", content);
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/review/submit", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(RateActivity.this,
                        "提交失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    int code = json.optInt("code", -1);
                    String msg = json.optString("msg");
                    runOnUiThread(() -> {
                        Toast.makeText(RateActivity.this,
                                code == 200 ? "评价已提交，感谢反馈" : msg,
                                Toast.LENGTH_LONG).show();
                        if (code == 200) {
                            finish();
                        }
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(RateActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }
}
