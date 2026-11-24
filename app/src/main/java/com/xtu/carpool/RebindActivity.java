package com.xtu.carpool;

import android.os.Bundle;
import android.text.TextUtils;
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

/**
 * 换绑手机号：只换 phone，学号不变，行程 / 申请 / 评价都不受影响。
 * 校验方式：学号 + 当前密码 + 新手机号（不能用别人的手机号）。
 */
public class RebindActivity extends AppCompatActivity {

    private EditText stuIdEt;
    private EditText pwdEt;
    private EditText newPhoneEt;
    private EditText newPhone2Et;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rebind);

        stuIdEt = findViewById(R.id.et_rebind_stu);
        pwdEt = findViewById(R.id.et_rebind_pwd);
        newPhoneEt = findViewById(R.id.et_rebind_phone);
        newPhone2Et = findViewById(R.id.et_rebind_phone2);
        Button submit = findViewById(R.id.btn_rebind_submit);

        stuIdEt.setText(SpUtil.getLastStuId(this));
        findViewById(R.id.tv_rebind_back).setOnClickListener(v -> finish());
        submit.setOnClickListener(v -> onSubmit());
    }

    private void onSubmit() {
        String stuId = stuIdEt.getText().toString().trim();
        String pwd = pwdEt.getText().toString().trim();
        String newPhone = newPhoneEt.getText().toString().trim();
        String newPhone2 = newPhone2Et.getText().toString().trim();

        if (TextUtils.isEmpty(stuId)) {
            Toast.makeText(this, "请填学号，用来确认是同一账号", Toast.LENGTH_SHORT).show();
            return;
        }
        if (pwd.length() < 6) {
            Toast.makeText(this, "请填当前密码", Toast.LENGTH_SHORT).show();
            return;
        }
        if (newPhone.length() != 11) {
            Toast.makeText(this, "新手机号应为 11 位", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!newPhone.equals(newPhone2)) {
            Toast.makeText(this, "两次输入的新手机号不一样", Toast.LENGTH_SHORT).show();
            return;
        }

        JSONObject body = new JSONObject();
        try {
            body.put("userId", SpUtil.getUserId(this));
            body.put("stuId", stuId);
            body.put("password", HashUtil.sha256(pwd));
            body.put("newPhone", newPhone);
        } catch (JSONException ignored) {
        }

        HttpUtil.postJson("/api/user/rebind", body.toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> Toast.makeText(RebindActivity.this,
                        "网络请求失败：" + e.getMessage(), Toast.LENGTH_LONG).show());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String resp = response.body().string();
                try {
                    JSONObject json = new JSONObject(resp);
                    String msg = json.optString("msg");
                    boolean succ = json.optInt("code", -1) == 200;
                    runOnUiThread(() -> {
                        Toast.makeText(RebindActivity.this, msg, Toast.LENGTH_LONG).show();
                        if (succ) {
                            SpUtil.saveLastAccount(RebindActivity.this, newPhone,
                                    stuIdEt.getText().toString().trim());
                            finish();
                        }
                    });
                } catch (JSONException e) {
                    runOnUiThread(() -> Toast.makeText(RebindActivity.this,
                            "数据解析失败", Toast.LENGTH_SHORT).show());
                }
            }
        });
    }
}
