package com.xtu.carpool;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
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

/**
 * 页面1：登录 / 注册
 * 登录：手机号 + 密码；注册：手机号 + 学号 + 密码（同一个学号只能有一个账号）。
 * 忘记密码走 ResetActivity：学号 + 原手机号 + 新密码。
 * 换了手机号：登录后在「我的」里换绑，学号与历史数据都不变。
 */
public class LoginActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD = 6;

    private EditText phoneEt;
    private EditText passwordEt;
    private EditText stuIdEt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 已登录（本地已保存 user_id）直接进首页
        if (SpUtil.getUserId(this) > 0) {
            goMain();
            return;
        }

        setContentView(R.layout.activity_login);

        phoneEt = findViewById(R.id.et_phone);
        passwordEt = findViewById(R.id.et_password);
        stuIdEt = findViewById(R.id.et_stu_id);
        Button loginBtn = findViewById(R.id.btn_login);
        Button registerBtn = findViewById(R.id.btn_register);
        TextView forgotView = findViewById(R.id.tv_forgot);

        phoneEt.setText(SpUtil.getLastPhone(this));
        stuIdEt.setText(SpUtil.getLastStuId(this));

        loginBtn.setOnClickListener(v -> onLoginClick());
        registerBtn.setOnClickListener(v -> onRegisterClick());
        forgotView.setOnClickListener(v -> {
            Intent intent = new Intent(this, ResetActivity.class);
            intent.putExtra("stuId", stuIdEt.getText().toString().trim());
            intent.putExtra("phone", phoneEt.getText().toString().trim());
            startActivity(intent);
        });
    }

    private void onLoginClick() {
        String phone = phoneEt.getText().toString().trim();
        String password = passwordEt.getText().toString().trim();
        if (!checkPhone(phone)) {
            return;
        }
        if (password.length() < MIN_PASSWORD) {
            Toast.makeText(this, "密码至少 6 位", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("phone", phone);
            body.put("password", HashUtil.sha256(password));
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/user/login", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(LoginActivity.this,
                        "网络请求失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) == 200) {
                        int userId = json.optInt("data", -1);
                        SpUtil.saveUserId(LoginActivity.this, userId);
                        SpUtil.saveLastAccount(LoginActivity.this, phone,
                                stuIdEt.getText().toString().trim());
                        runOnUiThread(() -> {
                            Toast.makeText(LoginActivity.this, "登录成功", Toast.LENGTH_SHORT).show();
                            goMain();
                        });
                    } else {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(LoginActivity.this, msg,
                                Toast.LENGTH_SHORT).show());
                    }
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(LoginActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private void onRegisterClick() {
        String phone = phoneEt.getText().toString().trim();
        String password = passwordEt.getText().toString().trim();
        String stuId = stuIdEt.getText().toString().trim();
        if (!checkPhone(phone)) {
            return;
        }
        if (stuId.length() < 9 || stuId.length() > 12 || !stuId.startsWith("20")) {
            Toast.makeText(this, "学号是 12 位、以 20 开头（9 位的老工号也行）", Toast.LENGTH_SHORT).show();
            return;
        }
        if (password.length() < MIN_PASSWORD) {
            Toast.makeText(this, "密码至少 6 位", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("phone", phone);
            body.put("stuId", stuId);
            body.put("password", HashUtil.sha256(password));
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/user/register", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(LoginActivity.this,
                        "网络请求失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    if (json.optInt("code", -1) == 200) {
                        JSONObject data = json.getJSONObject("data");
                        int userId = data.optInt("userId", -1);
                        SpUtil.saveUserId(LoginActivity.this, userId);
                        SpUtil.saveLastAccount(LoginActivity.this, phone, stuId);
                        runOnUiThread(() -> {
                            Toast.makeText(LoginActivity.this, "注册成功", Toast.LENGTH_SHORT).show();
                            goMain();
                        });
                    } else {
                        String msg = json.optString("msg");
                        runOnUiThread(() -> Toast.makeText(LoginActivity.this, msg,
                                Toast.LENGTH_LONG).show());
                    }
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(LoginActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private boolean checkPhone(String phone) {
        if (TextUtils.isEmpty(phone)) {
            Toast.makeText(this, "请输入手机号", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (phone.length() != 11) {
            Toast.makeText(this, "手机号应为 11 位", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void goMain() {
        startActivity(new Intent(LoginActivity.this, MainActivity.class));
        finish();
    }
}
