package edu.hitsz.sky.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * HTTP "cloud leaderboard" served next to the TCP room server.
 *
 * <p>The networking lab asks for one more network feature besides the two-player battle; this is
 * that feature. It is deliberately dependency free: the JDK's own {@code com.sun.net.httpserver}
 * is enough, so the standalone jar stays a single file and the Android client can talk to it with
 * plain {@code HttpURLConnection}.</p>
 *
 * <pre>
 * GET  /api/health
 * GET  /api/ranks?difficulty=NORMAL&amp;mode=SOLO&amp;limit=10
 * POST /api/ranks        {"name":"...","score":123,"stage":2,"difficulty":"NORMAL","mode":"SOLO"}
 * </pre>
 */
public final class CloudRankService implements AutoCloseable {
    public static final int DEFAULT_PORT = 8080;
    public static final String DEFAULT_STORE = "cloud-ranks.tsv";

    private static final int MAX_ROWS_PER_TABLE = 500;
    private static final int MAX_BODY_BYTES = 8 * 1024;
    private static final int MAX_NAME_LENGTH = 24;
    private static final int MAX_SCORE = 10_000_000;

    private final int port;
    private final Path store;
    private final Map<String, List<Entry>> tables = new TreeMap<>();
    private final ExecutorService workers = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "sky-cloud-rank");
        thread.setDaemon(true);
        return thread;
    });
    private HttpServer server;

    public CloudRankService(int port, Path store) throws IOException {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("HTTP port must be 1..65535");
        this.port = port;
        this.store = store.toAbsolutePath();
        load();
    }

    public int port() {
        return port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/health", this::handleHealth);
        server.createContext("/api/ranks", this::handleRanks);
        server.setExecutor(workers);
        server.start();
    }

    @Override public void close() {
        if (server != null) server.stop(0);
        workers.shutdownNow();
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        if (preflight(exchange)) return;
        respond(exchange, 200, "{\"ok\":true,\"service\":\"sky-cloud-ranks\"}");
    }

    private void handleRanks(HttpExchange exchange) throws IOException {
        if (preflight(exchange)) return;
        try {
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);
            if ("GET".equals(method)) {
                Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
                String difficulty = normalizeDifficulty(query.get("difficulty"));
                String mode = normalizeMode(query.get("mode"));
                int limit = limit(query.get("limit"));
                respond(exchange, 200, render(difficulty, mode, limit));
            } else if ("POST".equals(method)) {
                Map<String, String> body = readBody(exchange);
                Entry entry = validate(body);
                int place = insert(entry);
                respond(exchange, 200, "{\"ok\":true,\"rank\":" + place + "}");
            } else {
                respond(exchange, 405, failure("method-not-allowed"));
            }
        } catch (IllegalArgumentException bad) {
            respond(exchange, 400, failure(bad.getMessage()));
        } catch (RuntimeException problem) {
            respond(exchange, 500, failure("server-error"));
        }
    }

    /* ------------------------------------------------------------------ storage */

    private void load() throws IOException {
        if (!Files.isRegularFile(store)) return;
        for (String line : Files.readAllLines(store, StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\t", -1);
            if (parts.length < 6) continue;
            try {
                Entry entry = new Entry(parts[0], parts[1], parts[2], Integer.parseInt(parts[3]),
                        Integer.parseInt(parts[4]), Long.parseLong(parts[5]));
                table(entry.key()).add(entry);
            } catch (NumberFormatException ignored) {
                // A damaged row must not keep the leaderboard from starting.
            }
        }
        synchronized (tables) {
            for (List<Entry> rows : tables.values()) {
                rows.sort(ORDER);
                while (rows.size() > MAX_ROWS_PER_TABLE) rows.remove(rows.size() - 1);
            }
        }
    }

    private synchronized void persist() {
        StringBuilder text = new StringBuilder("# difficulty\tmode\tname\tscore\tstage\ttime\n");
        synchronized (tables) {
            for (List<Entry> rows : tables.values()) {
                for (Entry entry : rows) {
                    text.append(entry.difficulty).append('\t').append(entry.mode).append('\t')
                            .append(entry.name.replace('\t', ' ')).append('\t').append(entry.score)
                            .append('\t').append(entry.stage).append('\t').append(entry.time).append('\n');
                }
            }
        }
        try {
            Path parent = store.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path temp = store.resolveSibling(store.getFileName() + ".tmp");
            Files.write(temp, text.toString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, store, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException fallback) {
                Files.move(temp, store, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {
            // Losing the mirror on disk is not worth failing an accepted upload.
        }
    }

    private List<Entry> table(String key) {
        synchronized (tables) {
            List<Entry> rows = tables.get(key);
            if (rows == null) {
                rows = new ArrayList<>();
                tables.put(key, rows);
            }
            return rows;
        }
    }

    private int insert(Entry entry) {
        List<Entry> rows = table(entry.key());
        synchronized (rows) {
            rows.add(entry);
            rows.sort(ORDER);
            while (rows.size() > MAX_ROWS_PER_TABLE) rows.remove(rows.size() - 1);
            int place = rows.indexOf(entry) + 1;
            persist();
            return place;
        }
    }

    private String render(String difficulty, String mode, int limit) {
        List<Entry> rows = table(difficulty + '|' + mode);
        StringBuilder json = new StringBuilder("{\"ok\":true,\"difficulty\":\"")
                .append(difficulty).append("\",\"mode\":\"").append(mode).append("\",\"records\":[");
        synchronized (rows) {
            int written = 0;
            for (Entry entry : rows) {
                if (written >= limit) break;
                if (written > 0) json.append(',');
                json.append("{\"name\":\"").append(escape(entry.name)).append("\",\"score\":")
                        .append(entry.score).append(",\"stage\":").append(entry.stage)
                        .append(",\"time\":").append(entry.time).append('}');
                written++;
            }
        }
        return json.append("]}").toString();
    }

    /* ------------------------------------------------------------------ parsing */

    private static final Comparator<Entry> ORDER =
            Comparator.comparingInt((Entry entry) -> entry.score).reversed()
                    .thenComparingLong(entry -> entry.time);

    private Entry validate(Map<String, String> fields) {
        String name = text(fields.get("name"));
        if (name.isEmpty()) throw new IllegalArgumentException("name-required");
        if (name.length() > MAX_NAME_LENGTH) name = name.substring(0, MAX_NAME_LENGTH);
        int score;
        int stage;
        try {
            score = Integer.parseInt(text(fields.get("score")));
            stage = Integer.parseInt(text(fields.getOrDefault("stage", "1")));
        } catch (NumberFormatException bad) {
            throw new IllegalArgumentException("score-must-be-a-number");
        }
        if (score < 0 || score > MAX_SCORE) throw new IllegalArgumentException("score-out-of-range");
        if (stage < 1 || stage > 6) throw new IllegalArgumentException("stage-out-of-range");
        String difficulty = normalizeDifficulty(fields.get("difficulty"));
        String mode = normalizeMode(fields.get("mode"));
        return new Entry(difficulty, mode, name, score, stage, System.currentTimeMillis());
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static String normalizeDifficulty(String value) {
        String upper = text(value).toUpperCase(Locale.ROOT);
        if (upper.equals("EASY") || upper.equals("NORMAL") || upper.equals("HARD")) return upper;
        return "NORMAL";
    }

    private static String normalizeMode(String value) {
        String upper = text(value).toUpperCase(Locale.ROOT);
        if (upper.equals("SOLO") || upper.equals("COOP") || upper.equals("VERSUS")
                || upper.equals("ENDLESS")) return upper;
        return "SOLO";
    }

    private static int limit(String value) {
        try {
            int parsed = Integer.parseInt(text(value));
            return Math.max(1, Math.min(100, parsed));
        } catch (NumberFormatException ignored) {
            return 10;
        }
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> result = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int split = pair.indexOf('=');
            String key = split < 0 ? pair : pair.substring(0, split);
            String value = split < 0 ? "" : pair.substring(split + 1);
            result.put(decode(key), decode(value));
        }
        return result;
    }

    private static Map<String, String> readBody(HttpExchange exchange) throws IOException {
        byte[] raw;
        try (InputStream input = exchange.getRequestBody()) {
            raw = input.readNBytes(MAX_BODY_BYTES + 1);
        }
        if (raw.length > MAX_BODY_BYTES) throw new IllegalArgumentException("body-too-large");
        String body = new String(raw, StandardCharsets.UTF_8).trim();
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type != null && type.toLowerCase(Locale.ROOT).contains("x-www-form-urlencoded")) {
            Map<String, String> result = new LinkedHashMap<>();
            for (String pair : body.split("&")) {
                if (pair.isEmpty()) continue;
                int split = pair.indexOf('=');
                String key = split < 0 ? pair : pair.substring(0, split);
                String value = split < 0 ? "" : pair.substring(split + 1);
                result.put(decode(key), decode(value));
            }
            return result;
        }
        return parseJson(body);
    }

    /** Flat-object JSON reader: enough for the fixed upload payload, no dependency added. */
    private static Map<String, String> parseJson(String body) {
        if (body.isEmpty() || body.charAt(0) != '{') throw new IllegalArgumentException("json-object-required");
        Map<String, String> result = new LinkedHashMap<>();
        int index = 1;
        int length = body.length();
        while (index < length) {
            index = skipSpace(body, index);
            if (index < length && body.charAt(index) == '}') return result;
            index = skipSpace(body, index);
            int keyEnd = body.indexOf('"', index + 1);
            if (index >= length || body.charAt(index) != '"' || keyEnd < 0) {
                throw new IllegalArgumentException("json-key-required");
            }
            String key = unescape(body.substring(index + 1, keyEnd));
            index = skipSpace(body, keyEnd + 1);
            if (index >= length || body.charAt(index) != ':') throw new IllegalArgumentException("json-colon-required");
            index = skipSpace(body, index + 1);
            String value;
            if (index < length && body.charAt(index) == '"') {
                int valueEnd = index + 1;
                while (valueEnd < length && body.charAt(valueEnd) != '"') {
                    if (body.charAt(valueEnd) == '\\') valueEnd++;
                    valueEnd++;
                }
                if (valueEnd >= length) throw new IllegalArgumentException("json-string-unclosed");
                value = unescape(body.substring(index + 1, valueEnd));
                index = valueEnd + 1;
            } else {
                int valueEnd = index;
                while (valueEnd < length && ",}".indexOf(body.charAt(valueEnd)) < 0) valueEnd++;
                value = body.substring(index, valueEnd).trim();
                index = valueEnd;
            }
            result.put(key, value);
            index = skipSpace(body, index);
            if (index < length && body.charAt(index) == ',') index++;
        }
        throw new IllegalArgumentException("json-object-unclosed");
    }

    private static int skipSpace(String body, int index) {
        while (index < body.length() && Character.isWhitespace(body.charAt(index))) index++;
        return index;
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character != '\\' || i + 1 >= value.length()) {
                out.append(character);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case 'n': out.append('\n'); break;
                case 't': out.append('\t'); break;
                case 'r': out.append('\r'); break;
                case 'b': out.append('\b'); break;
                case 'f': out.append('\f'); break;
                case 'u':
                    if (i + 4 < value.length()) {
                        out.append((char) Integer.parseInt(value.substring(i + 1, i + 5), 16));
                        i += 4;
                    }
                    break;
                default: out.append(next);
            }
        }
        return out.toString();
    }

    private static String escape(String value) {
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (character < 0x20) out.append(String.format(Locale.ROOT, "\\u%04x", (int) character));
                    else out.append(character);
            }
        }
        return out.toString();
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (Exception ignored) {
            return value;
        }
    }

    private static String failure(String message) {
        return "{\"ok\":false,\"error\":\"" + escape(message == null ? "bad-request" : message) + "\"}";
    }

    /* ------------------------------------------------------------------ http plumbing */

    private static boolean preflight(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return true;
        }
        return false;
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        } finally {
            exchange.close();
        }
    }

    /** One accepted score row. */
    static final class Entry {
        final String difficulty;
        final String mode;
        final String name;
        final int score;
        final int stage;
        final long time;

        Entry(String difficulty, String mode, String name, int score, int stage, long time) {
            this.difficulty = difficulty;
            this.mode = mode;
            this.name = name;
            this.score = score;
            this.stage = stage;
            this.time = time;
        }

        String key() {
            return difficulty + '|' + mode;
        }
    }
}