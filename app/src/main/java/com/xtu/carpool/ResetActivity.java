package com.xtu.carpool;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.xtu.carpool.net.HttpUtil;
import com.xtu.carpool.util.HashUtil;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * 忘记密码：学号 + 原手机号 → 获取 6 位验证码 → 验证码 + 新密码 → 改完回登录页重新登录。
 * 注意：这一版没接短信网关（没有预算），验证码生成后直接在弹窗里显示，属于演示模式；
 * 以后买了短信服务，只需要把 HttpUtil 的 sendCodeTask 改成真正发送，这里不用动。
 */
public class ResetActivity extends AppCompatActivity {

    private static final int CODE_TTL_SECONDS = 60;

    private EditText stuIdEt;
    private EditText phoneEt;
    private EditText codeEt;
    private EditText pwdEt;
    private EditText pwd2Et;
    private Button sendBtn;
    private CountDownTimer timer;
    /** 防连点：发送中/提交中都不再响应用户点击 */
    private boolean sending = false;
    private boolean submitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset);

        stuIdEt = findViewById(R.id.et_reset_stu);
        phoneEt = findViewById(R.id.et_reset_phone);
        codeEt = findViewById(R.id.et_reset_code);
        pwdEt = findViewById(R.id.et_reset_pwd);
        pwd2Et = findViewById(R.id.et_reset_pwd2);
        sendBtn = findViewById(R.id.btn_reset_send);
        Button submit = findViewById(R.id.btn_reset_submit);

        String stu = getIntent().getStringExtra("stuId");
        stuIdEt.setText(stu == null ? "" : stu);
        String phone = getIntent().getStringExtra("phone");
        phoneEt.setText(phone == null ? "" : phone);

        findViewById(R.id.tv_reset_back).setOnClickListener(v -> finish());
        sendBtn.setOnClickListener(v -> onSendCode());
        submit.setOnClickListener(v -> onSubmit());
    }

    /** 获取验证码：先确认学号与手机号属于同一个账号，再生成 6 位码 */
    private void onSendCode() {
        if (sending) {
            return;
        }
        final String stuId = stuIdEt.getText().toString().trim();
        String phone = phoneEt.getText().toString().trim();
        if (TextUtils.isEmpty(stuId) || TextUtils.isEmpty(phone)) {
            Toast.makeText(this, "先填学号和原手机号", Toast.LENGTH_SHORT).show();
            return;
        }
        if (phone.length() != 11) {
            Toast.makeText(this, "手机号是 11 位", Toast.LENGTH_SHORT).show();
            return;
        }

        sending = true;
        sendBtn.setEnabled(false);
        sendBtn.setText("发送中…");

        JSONObject body = new JSONObject();
        try {
            body.put("stuId", stuId);
            body.put("phone", phone);
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/user/sendcode", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    sending = false;
                    sendBtn.setEnabled(true);
                    sendBtn.setText("获取验证码");
                    Toast.makeText(ResetActivity.this,
                            "发送失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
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
                            sending = false;
                            sendBtn.setEnabled(true);
                            sendBtn.setText("获取验证码");
                            Toast.makeText(ResetActivity.this, msg, Toast.LENGTH_LONG).show();
                        });
                        return;
                    }
                    JSONObject data = json.optJSONObject("data");
                    final String code = data == null ? "" : data.optString("code");
                    final String masked = data == null ? "" : data.optString("maskedPhone");
                    runOnUiThread(() -> {
                        sending = false;
                        startCountdown();
                        codeEt.setText(code);
                        new AlertDialog.Builder(ResetActivity.this)
                                .setTitle("验证码已生成")
                                .setMessage("演示环境未接短信网关，验证码直接显示：\n\n"
                                        + code + "\n\n已自动填进输入框，5 分钟内有效。"
                                        + (masked.isEmpty() ? "" : "（对应手机号 " + masked + "）"))
                                .setPositiveButton("知道了", null)
                                .show();
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> {
                        sending = false;
                        sendBtn.setEnabled(true);
                        sendBtn.setText("获取验证码");
                        Toast.makeText(ResetActivity.this,
                                "数据解析失败", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void startCountdown() {
        sendBtn.setEnabled(false);
        if (timer != null) {
            timer.cancel();
        }
        timer = new CountDownTimer(CODE_TTL_SECONDS * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                sendBtn.setText((millisUntilFinished / 1000) + " 秒后重发");
            }

            @Override
            public void onFinish() {
                sendBtn.setEnabled(true);
                sendBtn.setText("重新获取");
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
        }
    }

    private void onSubmit() {
        if (submitting) {
            return;
        }
        String phone = phoneEt.getText().toString().trim();
        String code = codeEt.getText().toString().trim();
        String pwd = pwdEt.getText().toString().trim();
        String pwd2 = pwd2Et.getText().toString().trim();

        if (TextUtils.isEmpty(phone)) {
            Toast.makeText(this, "手机号要填", Toast.LENGTH_SHORT).show();
            return;
        }
        if (code.length() != 6) {
            Toast.makeText(this, "验证码是 6 位，先点「获取验证码」", Toast.LENGTH_SHORT).show();
            return;
        }
        if (pwd.length() < 6) {
            Toast.makeText(this, "新密码至少 6 位", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!pwd.equals(pwd2)) {
            Toast.makeText(this, "两次输入的密码不一样", Toast.LENGTH_SHORT).show();
            return;
        }

        submitting = true;
        JSONObject body = new JSONObject();
        try {
            body.put("phone", phone);
            body.put("code", code);
            body.put("newPassword", HashUtil.sha256(pwd));
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/user/resetbycode", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    submitting = false;
                    Toast.makeText(ResetActivity.this,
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
                        submitting = false;
                        Toast.makeText(ResetActivity.this, msg, Toast.LENGTH_LONG).show();
                        if (succ) {
                            // 改完密码回登录页，用新密码重新登录
                            finish();
                        }
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> {
                        submitting = false;
                        Toast.makeText(ResetActivity.this,
                                "数据解析失败", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }
}
