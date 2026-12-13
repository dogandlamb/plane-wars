package edu.hitsz.sky.android;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import edu.hitsz.sky.android.dao.ScoreRecord;
import edu.hitsz.sky.android.dao.ScoreRecordDao;
import edu.hitsz.sky.android.dao.SQLiteScoreRecordDao;
import edu.hitsz.sky.core.Difficulty;
import edu.hitsz.sky.core.Mode;

/** Local preferences and SQLite-backed score records; game rules remain in the shared core. */
public final class GamePreferences {
    private static final String MIGRATION_FLAG = "records_migrated_to_sqlite";
    private final SharedPreferences store;
    private final ScoreRecordDao scores;

    public GamePreferences(Context context) {
        Context app = context.getApplicationContext();
        store = app.getSharedPreferences("sky_squad", Context.MODE_PRIVATE);
        scores = new SQLiteScoreRecordDao(app);
        migrateLegacyRecords();
    }

    public boolean developer() { return store.getBoolean("developer", false); }
    public boolean muted() { return store.getBoolean("muted", false); }
    public boolean vibration() { return store.getBoolean("vibration", true); }
    public boolean effects() { return store.getBoolean("effects", true); }
    public float bgmVolume() { return store.getFloat("bgm", .65f); }
    public float sfxVolume() { return store.getFloat("sfx", .8f); }
    public void setDeveloper(boolean value) { store.edit().putBoolean("developer", value).apply(); }
    public void setMuted(boolean value) { store.edit().putBoolean("muted", value).apply(); }
    public void setVibration(boolean value) { store.edit().putBoolean("vibration", value).apply(); }
    public void setEffects(boolean value) { store.edit().putBoolean("effects", value).apply(); }
    public void setBgmVolume(float value) { store.edit().putFloat("bgm", clamp(value)).apply(); }
    public void setSfxVolume(float value) { store.edit().putFloat("sfx", clamp(value)).apply(); }

    public Difficulty difficulty() {
        try { return Difficulty.valueOf(store.getString("difficulty", "NORMAL")); }
        catch (IllegalArgumentException ignored) { return Difficulty.NORMAL; }
    }

    public void setDifficulty(Difficulty difficulty) {
        store.edit().putString("difficulty", difficulty.name()).apply();
    }

    /** Address of the optional cloud leaderboard, kept as host[:port] so the scheme stays implicit. */
    public String cloudServer() {
        String value = store.getString("cloud_server", "10.0.2.2:8080");
        return value == null || value.trim().isEmpty() ? "10.0.2.2:8080" : value.trim();
    }

    public void setCloudServer(String value) {
        store.edit().putString("cloud_server", value == null ? "" : value.trim()).apply();
    }

    public int unlocked(Difficulty difficulty) {
        return Math.max(1, Math.min(5, store.getInt("unlocked_" + difficulty.name(), 1)));
    }

    public synchronized void complete(int stage, Difficulty difficulty, boolean developer) {
        int current = unlocked(difficulty);
        if (developer || stage < 1 || stage > 5 || stage > current) return;
        store.edit().putInt("unlocked_" + difficulty.name(), Math.max(current, Math.min(5, stage + 1)))
                .putBoolean("cleared_" + difficulty.name() + "_" + stage, true).apply();
    }

    public boolean cleared(int stage, Difficulty difficulty) {
        return store.getBoolean("cleared_" + difficulty.name() + "_" + stage, false);
    }

    public synchronized void record(String name, int score, int stage, Difficulty difficulty,
                                    boolean developer, Mode mode) {
        String displayName = name == null ? "" : name.trim();
        if (displayName.isEmpty()) displayName = "飞行员";
        if (displayName.length() > 24) displayName = displayName.substring(0, 24);
        String date = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date());
        Mode safeMode = mode == null ? Mode.SOLO : mode;
        scores.insert(new ScoreRecord(displayName, Math.max(0, score), stage,
                difficulty.name(), safeMode.name(), date, System.currentTimeMillis(), developer));
    }

    public synchronized List<Record> records(Difficulty difficulty, boolean developer) {
        List<Record> result = new ArrayList<>();
        for (ScoreRecord record : scores.findAll(difficulty.name(), developer)) {
            result.add(new Record(record));
        }
        return result;
    }

    /** Highest normal-mode record for a difficulty, used by the cloud upload button. */
    public synchronized Record bestRecord(Difficulty difficulty) {
        Record best = null;
        for (Record record : records(difficulty, false)) {
            if (best == null || record.score > best.score) best = record;
        }
        return best;
    }

    public synchronized void deleteRecord(Difficulty difficulty, boolean developer, int index) {
        List<Record> entries = records(difficulty, developer);
        if (index < 0 || index >= entries.size()) return;
        scores.delete(entries.get(index).id);
    }

    void listen(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        store.registerOnSharedPreferenceChangeListener(listener);
    }

    void stopListening(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        store.unregisterOnSharedPreferenceChangeListener(listener);
    }

    /** Moves the old SharedPreferences JSON records into rank.db exactly once. */
    private synchronized void migrateLegacyRecords() {
        if (store.getBoolean(MIGRATION_FLAG, false)) return;
        for (Difficulty difficulty : Difficulty.values()) {
            for (boolean developer : new boolean[]{false, true}) {
                String raw = store.getString(recordKey(difficulty, developer), null);
                if (raw == null) continue;
                try {
                    JSONArray array = new JSONArray(raw);
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject entry = array.optJSONObject(i);
                        if (entry == null) continue;
                        scores.insert(new ScoreRecord(
                                entry.optString("name", "飞行员"),
                                entry.optInt("score"),
                                entry.optInt("stage", 1),
                                difficulty.name(),
                                entry.optString("mode", "SOLO"),
                                entry.optString("date"),
                                entry.optLong("time"),
                                developer));
                    }
                } catch (JSONException ignored) {
                    // A damaged legacy entry should not block the new database.
                }
            }
        }
        store.edit().putBoolean(MIGRATION_FLAG, true).apply();
    }

    private static String recordKey(Difficulty difficulty, boolean developer) {
        return "records_" + difficulty.name() + (developer ? "_dev" : "_normal");
    }

    private static float clamp(float value) { return Math.max(0f, Math.min(1f, value)); }

    public static final class Record {
        public final long id;
        public final String name, date;
        public final int score, stage;
        public final Mode mode;

        private Record(ScoreRecord record) {
            id = record.id;
            name = record.name;
            score = record.score;
            stage = record.stage;
            date = record.date;
            mode = parseMode(record.mode);
        }

        private static Mode parseMode(String value) {
            try { return Mode.valueOf(value); }
            catch (IllegalArgumentException | NullPointerException ignored) { return Mode.SOLO; }
        }
    }
}
