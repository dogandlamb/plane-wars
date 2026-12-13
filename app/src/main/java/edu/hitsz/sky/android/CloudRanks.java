package edu.hitsz.sky.android;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plain {@link HttpURLConnection} client for the cloud leaderboard (networking lab, second feature).
 *
 * <p>Deliberately keeps the app free of third-party HTTP libraries: the course sample used OkHttp,
 * but the JDK client is enough here and keeps the offline build clean. All socket work happens on a
 * private worker thread; every callback is posted back to the main thread before it touches views.</p>
 */
public final class CloudRanks {
    public static final String DEFAULT_SERVER = "10.0.2.2:8080";

    public interface Callback {
        /** {@code ranks} is empty for an upload, otherwise the freshly fetched board. */
        void onRanks(String summary, List<Entry> ranks);
        void onError(String message);
    }

    public static final class Entry {
        public final String name;
        public final int score;
        public final int stage;

        Entry(String name, int score, int stage) {
            this.name = name;
            this.score = score;
            this.stage = stage;
        }
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "sky-cloud-ranks");
        thread.setDaemon(true);
        return thread;
    });
    private final Handler main = new Handler(Looper.getMainLooper());

    public void upload(String server, String name, int score, int stage, String difficulty,
                       String mode, final Callback callback) {
        io.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("name", name);
                body.put("score", score);
                body.put("stage", stage);
                body.put("difficulty", difficulty);
                body.put("mode", mode);
                String payload = post(server, body.toString());
                JSONObject answer = new JSONObject(payload);
                if (!answer.optBoolean("ok", false)) throw new IOException(readable(answer.optString("error", "")));
                postResult(callback, "上传成功，云端第 " + answer.optInt("rank", 0) + " 名", Collections.emptyList());
            } catch (Exception problem) {
                postFailure(callback, problem);
            }
        });
    }

    public void fetch(String server, String difficulty, int limit, final Callback callback) {
        io.execute(() -> {
            try {
                String payload = get(server, "/api/ranks?difficulty=" + difficulty + "&limit=" + limit);
                JSONObject answer = new JSONObject(payload);
                if (!answer.optBoolean("ok", false)) throw new IOException(readable(answer.optString("error", "")));
                JSONArray array = answer.optJSONArray("records");
                List<Entry> ranks = new ArrayList<>();
                if (array != null) {
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject row = array.optJSONObject(i);
                        if (row == null) continue;
                        ranks.add(new Entry(row.optString("name", "飞行员"), row.optInt("score"),
                                row.optInt("stage", 1)));
                    }
                }
                postResult(callback, "共 " + ranks.size() + " 条云端记录", ranks);
            } catch (Exception problem) {
                postFailure(callback, problem);
            }
        });
    }

    public void close() {
        io.shutdownNow();
    }

    private String get(String server, String path) throws IOException {
        HttpURLConnection connection = open(server, path);
        connection.setRequestMethod("GET");
        return read(connection);
    }

    private String post(String server, String body) throws IOException {
        HttpURLConnection connection = open(server, "/api/ranks");
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream output = connection.getOutputStream()) {
            output.write(bytes);
        }
        return read(connection);
    }

    private static HttpURLConnection open(String server, String path) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint(server, path)).openConnection();
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(4000);
        connection.setRequestProperty("Accept", "application/json");
        return connection;
    }

    static String endpoint(String server, String path) {
        String value = server == null ? "" : server.trim();
        if (value.isEmpty()) value = DEFAULT_SERVER;
        if (!value.startsWith("http://") && !value.startsWith("https://")) value = "http://" + value;
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        return value + path;
    }

    private static String read(HttpURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        InputStream input = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
        String body = "";
        if (input != null) {
            try (InputStream stream = input) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[2048];
                int count;
                while ((count = stream.read(chunk)) > 0) buffer.write(chunk, 0, count);
                body = buffer.toString(StandardCharsets.UTF_8.name());
            }
        }
        connection.disconnect();
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP " + status + (body.isEmpty() ? "" : "：" + body));
        }
        return body;
    }

    private void postResult(final Callback callback, final String summary, final List<Entry> ranks) {
        main.post(() -> callback.onRanks(summary, ranks));
    }

    private void postFailure(final Callback callback, final Exception problem) {
        String message = problem.getMessage();
        final String text = message == null ? problem.getClass().getSimpleName() : message;
        main.post(() -> callback.onError(text));
    }

    private static String readable(String code) {
        if (code == null || code.isEmpty()) return "服务端拒绝了这次请求";
        if ("name-required".equals(code)) return "名字不能为空";
        if ("score-must-be-a-number".equals(code)) return "分数格式不正确";
        if ("score-out-of-range".equals(code)) return "分数超出允许范围";
        if ("stage-out-of-range".equals(code)) return "关卡号超出允许范围";
        return code;
    }
}