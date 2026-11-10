package com.xtu.carpool.net;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 网络请求工具 v1.3（云端直连版）
 *
 * USE_CLOUD_DB = true  ：直接连云端数据库 REST 接口，电脑关不关都不影响
 * USE_CLOUD_DB = false ：走本机 / 局域网 Spring Boot 后端（答辩演示用）
 *
 * 两者对外都返回 {"code":200,"msg":"...","data":...}，
 * 因此 5 个 Activity 的解析代码不需要任何改动。
 *
 * 注意：Android 的 org.json.JSONException 是受检异常，
 * 本文件内部全部转成 IOException 处理，不向外抛出，避免编译报
 * “未报告的异常错误 JSONException”。
 */
public class HttpUtil {

    /** 运行形态开关：true = 云端数据库，false = 本机后端 */
    public static final boolean USE_CLOUD_DB = true;

    /** 本机 Spring Boot 地址：模拟器 10.0.2.2，真机填电脑局域网 IP */
    public static final String BASE_URL = "http://172.17.193.242:8080";

    /** 云端项目地址，形如 https://abcdefgh.supabase.co（结尾不要带斜杠和 /rest/v1） */
    public static final String CLOUD_URL = "https://ihkdoznagyhzvpqtuspr.supabase.co";

    /** 云端 anon / publishable key */
    public static final String CLOUD_KEY = "sb_publishable_57XbK2wR7SWfIzTYPJHN1w_tNeKdOA0";

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(3);

    private static final SimpleDateFormat FMT =
            new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);

    /** 云端任务：返回已经拼好的 envelope JSON；只会抛 IOException */
    private interface CloudTask {
        String run() throws IOException;
    }

    // ---------------------------------------------------------------- 对外接口

    public static void get(String url, Callback callback) {
        if (!USE_CLOUD_DB) {
            Request request = new Request.Builder().url(BASE_URL + url).get().build();
            CLIENT.newCall(request).enqueue(callback);
            return;
        }
        if ("/api/trip/list".equals(url)) {
            runCloud(callback, new CloudTask() {
                @Override
                public String run() throws IOException {
                    // 先把过期行程标记为 deleted，失败不影响列表返回
                    String now = FMT.format(new Date()).replace(" ", "%20");
                    try {
                        cloudWrite("PATCH", "/trip?status=neq.deleted&departTime=lt." + now,
                                "{\"status\":\"deleted\"}");
                    } catch (IOException ignored) {
                    }
                    String body = cloudGet("/trip?status=neq.deleted&order=departTime.asc");
                    return ok(parseArr(body));
                }
            });
            return;
        }
        if (url.startsWith("/api/trip/mine")) {
            final String userId = afterUserId(url);
            runCloud(callback, new CloudTask() {
                @Override
                public String run() throws IOException {
                         String body = cloudGet("/trip?userId=eq." + userId + "&status=neq.deleted&order=createTime.desc");
                    return ok(parseArr(body));
                }
            });
            return;
        }
        if (url.startsWith("/api/trip/") && !url.startsWith("/api/trip/extra")) {
            final String tripId = url.substring("/api/trip/".length());
            runCloud(callback, new CloudTask() {
                @Override
                public String run() throws IOException {
                        JSONArray arr = parseArr(cloudGet("/trip?tripId=eq." + tripId + "&status=neq.deleted"));
                    if (arr.length() == 0) {
                        return fail(400, "行程不存在或已删除");
                    }
                    return ok(arr.optJSONObject(0));
                }
            });
            return;
        }
        if (url.startsWith("/api/booking/byTrips")) {
            final String ids = afterKey(url, "tripIds=");
            runCloud(callback, new CloudTask() {
                @Override
                public String run() throws IOException {
                    if (ids.isEmpty() || "-1".equals(ids)) {
                        return ok(new JSONArray());
                    }
                    String body = cloudGet("/booking?tripId=in.(" + ids
                            + ")&status=neq.cancelled&order=bookingId.asc");
                    return ok(parseArr(body));
                }
            });
            return;
        }
        if (url.startsWith("/api/trip/extra")) {
            final String tripId = afterKey(url, "tripId=");
            final String userId = afterKey(url, "userId=");
            runCloud(callback, new CloudTask() {
                @Override
                public String run() throws IOException {
                    return ok(extraOf(tripId, userId));
                }
            });
            return;
        }
        if (url.startsWith("/api/review/credit")) {
            final String userId = afterKey(url, "userId=");
            runCloud(callback, new CloudTask() {
                @Override
                public String run() throws IOException {
                    return ok(creditOf(userId));
                }
            });
            return;
        }
        runCloud(callback, new CloudTask() {
            @Override
            public String run() {
                return fail(404, "接口不存在");
            }
        });
    }

    public static void postJson(String url, String json, Callback callback) {
        if (!USE_CLOUD_DB) {
            RequestBody body = RequestBody.create(json, JSON);
            Request request = new Request.Builder().url(BASE_URL + url).post(body).build();
            CLIENT.newCall(request).enqueue(callback);
            return;
        }
        if ("/api/user/register".equals(url)) {
            runCloud(callback, registerTask(json));
            return;
        }
        if ("/api/user/login".equals(url)) {
            runCloud(callback, loginTask(json));
            return;
        }
        if ("/api/trip/publish".equals(url)) {
            runCloud(callback, publishTask(json));
            return;
        }
        if ("/api/trip/updateStatus".equals(url)) {
            runCloud(callback, updateStatusTask(json));
            return;
        }
        if ("/api/booking/apply".equals(url)) {
            runCloud(callback, applyTask(json));
            return;
        }
        if ("/api/booking/handle".equals(url)) {
            runCloud(callback, handleTask(json));
            return;
        }
        if ("/api/review/submit".equals(url)) {
            runCloud(callback, reviewTask(json));
            return;
        }
        runCloud(callback, new CloudTask() {
            @Override
            public String run() {
                return fail(404, "接口不存在");
            }
        });
    }

    // ---------------------------------------------------------------- 业务实现

    private static CloudTask registerTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                JSONObject row = new JSONObject();
                put(row, "phone", in.optString("phone"));
                put(row, "stuId", in.optString("stuId"));

                Response resp = cloudWrite("POST", "/appuser", row.toString());
                int code = resp.code();
                String body = readBody(resp);
                if (code >= 400) {
                    if (code == 409) {
                        return fail(400, "该账号已注册，请直接登录");
                    }
                    return fail(400, "注册失败：" + brief(body));
                }
                JSONArray arr = parseArr(body);
                if (arr.length() == 0) {
                    return fail(400, "注册失败，请重试");
                }
                return ok(arr.optJSONObject(0));
            }
        };
    }

    private static CloudTask loginTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                String phone = enc(in.optString("phone"));
                String stuId = enc(in.optString("stuId"));
                JSONArray arr = parseArr(cloudGet("/appuser?phone=eq." + phone
                        + "&stuId=eq." + stuId + "&select=userId"));
                if (arr.length() == 0) {
                    return fail(400, "手机号或学号不正确");
                }
                JSONObject row = arr.optJSONObject(0);
                return ok(row == null ? -1 : row.optInt("userId", -1));
            }
        };
    }

    private static CloudTask publishTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                String startPlace = in.optString("startPlace");
                String endPlace = in.optString("endPlace");
                String departTime = in.optString("departTime");
                if (startPlace.isEmpty() || endPlace.isEmpty()) {
                    return fail(400, "出发地和目的地不能为空");
                }
                String now = FMT.format(new Date());
                if (departTime.compareTo(now) < 0) {
                    return fail(400, "出发时间不能早于当前时间");
                }

                JSONObject row = new JSONObject();
                put(row, "userId", in.optInt("userId", -1));
                put(row, "startPlace", startPlace);
                put(row, "endPlace", endPlace);
                put(row, "departTime", departTime);
                put(row, "seatLeft", in.optInt("seatLeft", 1));
                put(row, "contact", in.optString("contact"));
                put(row, "remark", in.optString("remark"));
                put(row, "carInfo", in.optString("carInfo"));
                put(row, "status", "normal");

                Response resp = cloudWrite("POST", "/trip", row.toString());
                int code = resp.code();
                String body = readBody(resp);
                if (code >= 400) {
                    return fail(400, "发布失败：" + brief(body));
                }
                JSONArray arr = parseArr(body);
                if (arr.length() == 0) {
                    return fail(400, "发布失败，请重试");
                }
                return ok(arr.optJSONObject(0));
            }
        };
    }

    private static CloudTask updateStatusTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                String status = in.optString("status");
                if (!"normal".equals(status) && !"full".equals(status) && !"deleted".equals(status)) {
                    return fail(400, "状态取值不合法");
                }
                int tripId = in.optInt("tripId", -1);
                if (tripId <= 0) {
                    return fail(400, "行程编号不合法");
                }

                JSONObject patch = new JSONObject();
                put(patch, "status", status);
                // 标记已满 => 座位清零；取消已满 => 先还 1 个座位，再让候补自动递补
                if ("full".equals(status)) {
                    put(patch, "seatLeft", 0);
                } else if ("normal".equals(status)) {
                    JSONObject trip = firstTrip(tripId);
                    if (trip != null && trip.optInt("seatLeft", 0) <= 0) {
                        put(patch, "seatLeft", 1);
                    }
                }

                Response resp = cloudWrite("PATCH", "/trip?tripId=eq." + tripId, patch.toString());
                String body = readBody(resp);
                if (resp.code() >= 400) {
                    return fail(400, "操作失败：" + brief(body));
                }

                if ("normal".equals(status)) {
                    String promoted = promoteWaitlist(tripId);
                    if (promoted != null) {
                        JSONObject data = new JSONObject();
                        put(data, "promoted", promoted);
                        return ok(data);
                    }
                }
                return ok(null);
            }
        };
    }

    /** 乘客提交拼车申请：status = pending（有空位）/ waiting（已满进候补） */
    private static CloudTask applyTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                int tripId = in.optInt("tripId", -1);
                int userId = in.optInt("userId", -1);
                if (tripId <= 0 || userId <= 0) {
                    return fail(400, "行程或账号信息不完整");
                }
                String status = in.optString("status");
                if (!"pending".equals(status) && !"waiting".equals(status)) {
                    status = "pending";
                }

                JSONArray exists = parseArr(cloudGet("/booking?tripId=eq." + tripId
                        + "&userId=eq." + userId
                        + "&status=in.(pending,waiting,accepted)&select=bookingId"));
                if (exists.length() > 0) {
                    return fail(400, "你已经申请过这趟了，等车主处理就行");
                }

                JSONObject row = new JSONObject();
                put(row, "tripId", tripId);
                put(row, "userId", userId);
                put(row, "contact", in.optString("contact"));
                put(row, "tripInfo", in.optString("tripInfo"));
                put(row, "status", status);

                Response resp = cloudWrite("POST", "/booking", row.toString());
                String body = readBody(resp);
                if (resp.code() >= 400) {
                    return fail(400, "申请失败：" + brief(body));
                }
                JSONArray arr = parseArr(body);
                if (arr.length() == 0) {
                    return fail(400, "申请失败，请重试");
                }
                return ok(arr.optJSONObject(0));
            }
        };
    }

    /** 车主处理申请：accept 同意占座 / reject 拒绝 / remove 移除已同意的乘客并自动递补 */
    private static CloudTask handleTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                int bookingId = in.optInt("bookingId", -1);
                String action = in.optString("action");
                if (bookingId <= 0) {
                    return fail(400, "申请编号不合法");
                }

                JSONArray rows = parseArr(cloudGet("/booking?bookingId=eq." + bookingId
                        + "&select=bookingId,tripId,contact,status"));
                if (rows.length() == 0) {
                    return fail(400, "这条申请不存在或已被处理");
                }
                JSONObject booking = rows.optJSONObject(0);
                int tripId = booking == null ? -1 : booking.optInt("tripId", -1);
                if (tripId <= 0) {
                    return fail(400, "申请数据异常");
                }

                if ("reject".equals(action)) {
                    return setBookingStatus(bookingId, "rejected", null);
                }

                if ("remove".equals(action)) {
                    setBookingStatus(bookingId, "cancelled", null);
                    releaseSeat(tripId);
                    String promoted = promoteWaitlist(tripId);
                    JSONObject data = new JSONObject();
                    put(data, "promoted", promoted == null ? JSONObject.NULL : promoted);
                    return ok(data);
                }

                if (!"accept".equals(action)) {
                    return fail(400, "不支持的处理动作");
                }

                JSONObject trip = firstTrip(tripId);
                if (trip == null) {
                    return fail(400, "行程不存在或已删除");
                }
                int seats = trip.optInt("seatLeft", 0);
                if (seats <= 0) {
                    return fail(400, "这趟已经没空位了，先移除一位或取消已满");
                }
                JSONObject patch = new JSONObject();
                put(patch, "seatLeft", seats - 1);
                if (seats - 1 <= 0) {
                    put(patch, "status", "full");
                }
                cloudWrite("PATCH", "/trip?tripId=eq." + tripId, patch.toString());
                return setBookingStatus(bookingId, "accepted", null);
            }
        };
    }

    /** 提交评价：1~5 星 + 标签 + 文字 */
    private static CloudTask reviewTask(final String json) {
        return new CloudTask() {
            @Override
            public String run() throws IOException {
                JSONObject in = parseObj(json);
                int tripId = in.optInt("tripId", -1);
                int fromUserId = in.optInt("fromUserId", -1);
                int toUserId = in.optInt("toUserId", -1);
                int score = in.optInt("score", 5);
                if (tripId <= 0 || fromUserId <= 0 || toUserId <= 0) {
                    return fail(400, "评价信息不完整");
                }
                if (score < 1 || score > 5) {
                    score = 5;
                }
                // 同一趟、同一个人只能评一次
                JSONArray exists = parseArr(cloudGet("/review?tripId=eq." + tripId
                        + "&fromUserId=eq." + fromUserId + "&select=reviewId"));
                if (exists.length() > 0) {
                    return fail(400, "这趟你已经评价过了");
                }
                JSONObject row = new JSONObject();
                put(row, "tripId", tripId);
                put(row, "fromUserId", fromUserId);
                put(row, "toUserId", toUserId);
                put(row, "score", score);
                put(row, "tags", in.optString("tags"));
                put(row, "content", in.optString("content"));

                Response resp = cloudWrite("POST", "/review", row.toString());
                String body = readBody(resp);
                if (resp.code() >= 400) {
                    return fail(400, "评价提交失败：" + brief(body));
                }
                return ok(null);
            }
        };
    }

    /** 详情页附加信息：车主学号、车辆、信用分、我是否成行/已评价 */
    private static JSONObject extraOf(String tripId, String userId) throws IOException {
        JSONObject out = new JSONObject();
        JSONArray trips = parseArr(cloudGet("/trip?tripId=eq." + tripId));
        JSONObject trip = trips.length() == 0 ? null : trips.optJSONObject(0);
        int ownerId = trip == null ? -1 : trip.optInt("userId", -1);

        String stuId = "";
        if (ownerId > 0) {
            JSONArray users = parseArr(cloudGet("/appuser?userId=eq." + ownerId + "&select=stuId"));
            if (users.length() > 0) {
                JSONObject u = users.optJSONObject(0);
                stuId = u == null ? "" : u.optString("stuId");
            }
        }
        put(out, "ownerUserId", ownerId);
        put(out, "ownerStuId", stuId);
        put(out, "carInfo", trip == null ? "" : trip.optString("carInfo"));

        JSONObject credit = creditOf(String.valueOf(ownerId));
        put(out, "creditAvg", credit.optDouble("avg", 0));
        put(out, "creditCount", credit.optInt("count", 0));

        boolean joined = false;
        boolean reviewed = false;
        if (ownerId > 0) {
            JSONArray joinedRows = parseArr(cloudGet("/booking?tripId=eq." + tripId
                    + "&userId=eq." + userId + "&status=eq.accepted&select=bookingId"));
            joined = joinedRows.length() > 0;
            JSONArray reviewedRows = parseArr(cloudGet("/review?tripId=eq." + tripId
                    + "&fromUserId=eq." + userId + "&select=reviewId"));
            reviewed = reviewedRows.length() > 0;
        }
        put(out, "joined", joined);
        put(out, "reviewed", reviewed);
        return out;
    }

    /** 平均分与评价条数（保留 1 位小数） */
    private static JSONObject creditOf(String userId) throws IOException {
        JSONObject out = new JSONObject();
        int n = 0;
        double sum = 0;
        if (userId != null && !userId.isEmpty() && !"-1".equals(userId)) {
            JSONArray rows = parseArr(cloudGet("/review?toUserId=eq." + userId + "&select=score"));
            n = rows.length();
            for (int i = 0; i < n; i++) {
                JSONObject r = rows.optJSONObject(i);
                sum += r == null ? 0 : r.optInt("score", 0);
            }
        }
        double avg = n == 0 ? 0 : sum / n;
        put(out, "avg", Math.round(avg * 10) / 10.0);
        put(out, "count", n);
        return out;
    }

    // ---------------------------------------------------------------- 拼车辅助

    private static JSONObject firstTrip(int tripId) throws IOException {
        JSONArray arr = parseArr(cloudGet("/trip?tripId=eq." + tripId
                + "&status=neq.deleted&select=tripId,seatLeft,status"));
        return arr.length() == 0 ? null : arr.optJSONObject(0);
    }

    private static String setBookingStatus(int bookingId, String status, String extra) throws IOException {
        JSONObject patch = new JSONObject();
        put(patch, "status", status);
        Response resp = cloudWrite("PATCH", "/booking?bookingId=eq." + bookingId, patch.toString());
        String body = readBody(resp);
        if (resp.code() >= 400) {
            return fail(400, "处理失败：" + brief(body));
        }
        return ok(null);
    }

    /** 移除乘客后归还一个座位；座位从 0 变 1 时如果还是 full，恢复 normal */
    private static void releaseSeat(int tripId) throws IOException {
        JSONObject trip = firstTrip(tripId);
        if (trip == null) {
            return;
        }
        int seats = trip.optInt("seatLeft", 0);
        JSONObject patch = new JSONObject();
        put(patch, "seatLeft", seats + 1);
        if ("full".equals(trip.optString("status"))) {
            put(patch, "status", "normal");
        }
        cloudWrite("PATCH", "/trip?tripId=eq." + tripId, patch.toString());
    }

    /**
     * 自动递补：取最早一条 waiting 的候补，改成 accepted 并占掉一个座位。
     * 返回递补者的联系方式，没有候补返回 null。
     */
    private static String promoteWaitlist(int tripId) throws IOException {
        JSONArray arr = parseArr(cloudGet("/booking?tripId=eq." + tripId
                + "&status=eq.waiting&order=bookingId.asc&limit=1&select=bookingId,contact"));
        if (arr.length() == 0) {
            return null;
        }
        JSONObject first = arr.optJSONObject(0);
        if (first == null) {
            return null;
        }
        int bookingId = first.optInt("bookingId", -1);

        JSONObject trip = firstTrip(tripId);
        if (trip == null) {
            return null;
        }
        int seats = trip.optInt("seatLeft", 0);
        JSONObject tripPatch = new JSONObject();
        int left = seats - 1;
        put(tripPatch, "seatLeft", left < 0 ? 0 : left);
        if (left <= 0) {
            put(tripPatch, "status", "full");
        }
        cloudWrite("PATCH", "/trip?tripId=eq." + tripId, tripPatch.toString());

        JSONObject patch = new JSONObject();
        put(patch, "status", "accepted");
        cloudWrite("PATCH", "/booking?bookingId=eq." + bookingId, patch.toString());
        return first.optString("contact");
    }

    // ---------------------------------------------------------------- 底层工具

    private static void runCloud(final Callback callback, final CloudTask task) {
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                Request dummy = new Request.Builder().url(CLOUD_URL + "/rest/v1/trip").build();
                Call call = CLIENT.newCall(dummy);
                try {
                    callback.onResponse(call, synth(dummy, task.run()));
                } catch (IOException e) {
                    callback.onFailure(call, e);
                }
            }
        });
    }

    private static Response synth(Request req, String body) {
        return new Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(ResponseBody.create(body, JSON))
                .build();
    }

    private static Request.Builder baseBuilder(String suffix) {
        return new Request.Builder()
                .url(CLOUD_URL + "/rest/v1" + suffix)
                .addHeader("apikey", CLOUD_KEY)
                .addHeader("Authorization", "Bearer " + CLOUD_KEY)
                .addHeader("Accept", "application/json");
    }

    private static String cloudGet(String suffix) throws IOException {
        return readBody(CLIENT.newCall(baseBuilder(suffix).get().build()).execute());
    }

    private static Response cloudWrite(String method, String suffix, String json) throws IOException {
        RequestBody body = RequestBody.create(json, JSON);
        Request req = baseBuilder(suffix)
                .addHeader("Prefer", "return=representation")
                .method(method, body)
                .build();
        return CLIENT.newCall(req).execute();
    }

    private static String readBody(Response resp) throws IOException {
        try {
            return resp.body() == null ? "" : resp.body().string();
        } finally {
            resp.close();
        }
    }

    /** 解析 JSON 对象，把受检的 JSONException 转成 IOException */
    private static JSONObject parseObj(String s) throws IOException {
        try {
            return new JSONObject(s);
        } catch (JSONException e) {
            throw new IOException("数据格式异常：" + e.getMessage());
        }
    }

    /** 解析 JSON 数组，同上 */
    private static JSONArray parseArr(String s) throws IOException {
        try {
            return new JSONArray(s);
        } catch (JSONException e) {
            throw new IOException("数据格式异常：" + e.getMessage());
        }
    }

    /** 安全 put，吞掉 JSONException */
    private static void put(JSONObject obj, String key, Object value) {
        try {
            obj.put(key, value);
        } catch (JSONException ignored) {
        }
    }

    private static String ok(Object data) {
        JSONObject o = new JSONObject();
        put(o, "code", 200);
        put(o, "msg", "操作成功");
        put(o, "data", data == null ? JSONObject.NULL : data);
        return o.toString();
    }

    private static String fail(int code, String msg) {
        JSONObject o = new JSONObject();
        put(o, "code", code);
        put(o, "msg", msg);
        put(o, "data", JSONObject.NULL);
        return o.toString();
    }

    private static String afterKey(String url, String key) {
        int i = url.indexOf(key);
        if (i < 0) {
            return "";
        }
        String s = url.substring(i + key.length());
        int amp = s.indexOf('&');
        return amp >= 0 ? s.substring(0, amp) : s;
    }

    private static String afterUserId(String url) {
        int i = url.indexOf("userId=");
        if (i < 0) {
            return "-1";
        }
        String s = url.substring(i + "userId=".length());
        int amp = s.indexOf('&');
        return amp >= 0 ? s.substring(0, amp) : s;
    }

    private static String enc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == '.' || c == '~') {
                sb.append(c);
            } else {
                sb.append(String.format("%%%02X", (int) c));
            }
        }
        return sb.toString();
    }

    private static String brief(String body) {
        if (body == null) {
            return "未知错误";
        }
        return body.length() > 80 ? body.substring(0, 80) : body;
    }
}
