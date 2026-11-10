package com.xtu.carpool;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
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
 * 页面1：登录注册界面
 * 流程：输入手机号 + 学号 → 先调注册接口；
 * 若提示「已注册」再调登录接口，成功保存 user_id 后进入首页。
 */
public class LoginActivity extends AppCompatActivity {

    private EditText phoneEt;
    private EditText stuIdEt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 已登录（本地已保存 user_id）直接进首页，不必每次打开都重新登录
        if (SpUtil.getUserId(this) > 0) {
            goMain();
            return;
        }

        setContentView(R.layout.activity_login);

        phoneEt = findViewById(R.id.et_phone);
        stuIdEt = findViewById(R.id.et_stu_id);
        Button loginBtn = findViewById(R.id.btn_login);

        // 上次登录过的手机号/学号自动回填，省得每次重敲 11 位
        phoneEt.setText(SpUtil.getLastPhone(this));
        stuIdEt.setText(SpUtil.getLastStuId(this));
        if (!TextUtils.isEmpty(SpUtil.getLastPhone(this))) {
            stuIdEt.requestFocus();
            stuIdEt.setSelection(stuIdEt.getText().length());
        }

        loginBtn.setOnClickListener(v -> onLoginClick());
    }

    private void onLoginClick() {
        String phone = phoneEt.getText().toString().trim();
        String stuId = stuIdEt.getText().toString().trim();

        if (TextUtils.isEmpty(phone)) {
            Toast.makeText(this, "请输入手机号", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(stuId)) {
            Toast.makeText(this, "请输入学号/工号", Toast.LENGTH_SHORT).show();
            return;
        }

        // 先注册：新用户注册成功直接进入首页；已注册用户接口会报错，转登录
        doRegister(phone, stuId);
    }

    private void doRegister(String phone, String stuId) {
        JSONObject body = new JSONObject();
        try {
            body.put("phone", phone);
            body.put("stuId", stuId);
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
                    int code = json.optInt("code", -1);
                    if (code == 200) {
                        // 注册成功：data 是用户对象，取 userId 保存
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
                        if (msg.contains("已注册")) {
                            doLogin(phone, stuId);
                        } else {
                            runOnUiThread(() -> Toast.makeText(LoginActivity.this, msg,
                                    Toast.LENGTH_SHORT).show());
                        }
                    }
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(LoginActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private void doLogin(String phone, String stuId) {
        JSONObject body = new JSONObject();
        try {
            body.put("phone", phone);
            body.put("stuId", stuId);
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
                        // 登录成功：data 即 user_id
                        int userId = json.optInt("data", -1);
                        SpUtil.saveUserId(LoginActivity.this, userId);
                        SpUtil.saveLastAccount(LoginActivity.this, phone, stuId);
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

    private void goMain() {
        startActivity(new Intent(LoginActivity.this, MainActivity.class));
        finish();
    }
}
