package com.xtu.carpool;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.HashUtil;
import com.xtu.carpool.util.SpUtil;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/** 登录后改密码：原密码对上才能改，改完仍然用这个账号，不需要重新登录 */
public class ChangePasswordActivity extends AppCompatActivity {

    private EditText oldEt;
    private EditText newEt;
    private EditText new2Et;
    private Button submitBtn;
    private boolean submitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        oldEt = findViewById(R.id.et_cp_old);
        newEt = findViewById(R.id.et_cp_new);
        new2Et = findViewById(R.id.et_cp_new2);
        submitBtn = findViewById(R.id.btn_cp_submit);

        findViewById(R.id.tv_cp_back).setOnClickListener(v -> finish());
        submitBtn.setOnClickListener(v -> onSubmit());
    }

    private void onSubmit() {
        if (submitting) {
            return;
        }
        int userId = SpUtil.getUserId(this);
        if (userId <= 0) {
            Toast.makeText(this, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        String oldPwd = oldEt.getText().toString().trim();
        String newPwd = newEt.getText().toString().trim();
        String newPwd2 = new2Et.getText().toString().trim();

        if (oldPwd.isEmpty()) {
            Toast.makeText(this, "请填当前密码", Toast.LENGTH_SHORT).show();
            return;
        }
        if (newPwd.length() < 6) {
            Toast.makeText(this, "新密码至少 6 位", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!newPwd.equals(newPwd2)) {
            Toast.makeText(this, "两次输入的新密码不一样", Toast.LENGTH_SHORT).show();
            return;
        }

        submitting = true;
        submitBtn.setEnabled(false);
        submitBtn.setText("提交中…");

        JSONObject body = new JSONObject();
        try {
            body.put("userId", userId);
            body.put("oldPassword", HashUtil.sha256(oldPwd));
            body.put("newPassword", HashUtil.sha256(newPwd));
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/user/changepwd", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    restore();
                    Toast.makeText(ChangePasswordActivity.this,
                            "网络请求失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    String msg = json.optString("msg");
                    boolean succ = json.optInt("code", -1) == 200;
                    runOnUiThread(() -> {
                        Toast.makeText(ChangePasswordActivity.this, msg, Toast.LENGTH_LONG).show();
                        if (succ) {
                            finish();
                        } else {
                            restore();
                        }
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> {
                        restore();
                        Toast.makeText(ChangePasswordActivity.this,
                                "数据解析失败", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void restore() {
        submitting = false;
        submitBtn.setEnabled(true);
        submitBtn.setText("保存新密码");
    }
}
