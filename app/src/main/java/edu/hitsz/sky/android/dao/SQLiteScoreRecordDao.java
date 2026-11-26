package edu.hitsz.sky.android.dao;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** SQLite implementation of the leaderboard DAO. */
public final class SQLiteScoreRecordDao implements ScoreRecordDao {
    private final RankDbHelper helper;

    public SQLiteScoreRecordDao(Context context) {
        helper = new RankDbHelper(context.getApplicationContext());
    }

    @Override public List<ScoreRecord> findAll(String difficulty, boolean developer) {
        List<ScoreRecord> result = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        String[] args = {difficulty, developer ? "1" : "0"};
        try (Cursor cursor = db.query(RankDbHelper.TABLE, null,
                "difficulty=? AND developer=?", args, null, null,
                "score DESC, time DESC")) {
            int id = cursor.getColumnIndexOrThrow("_id");
            int name = cursor.getColumnIndexOrThrow("name");
            int score = cursor.getColumnIndexOrThrow("score");
            int stage = cursor.getColumnIndexOrThrow("stage");
            int mode = cursor.getColumnIndexOrThrow("mode");
            int date = cursor.getColumnIndexOrThrow("date");
            int time = cursor.getColumnIndexOrThrow("time");
            while (cursor.moveToNext()) {
                result.add(new ScoreRecord(cursor.getLong(id), cursor.getString(name),
                        cursor.getInt(score), cursor.getInt(stage), difficulty,
                        cursor.getString(mode), cursor.getString(date), cursor.getLong(time), developer));
            }
        }
        return result;
    }

    @Override public long insert(ScoreRecord record) {
        ContentValues values = new ContentValues();
        values.put("name", record.name);
        values.put("score", record.score);
        values.put("stage", record.stage);
        values.put("difficulty", record.difficulty);
        values.put("mode", record.mode);
        values.put("date", record.date);
        values.put("time", record.time);
        values.put("developer", record.developer ? 1 : 0);
        return helper.getWritableDatabase().insert(RankDbHelper.TABLE, null, values);
    }

    @Override public boolean delete(long id) {
        int removed = helper.getWritableDatabase().delete(RankDbHelper.TABLE,
                "_id=?", new String[]{Long.toString(id)});
        return removed > 0;
    }

    @Override public int count(String difficulty, boolean developer) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + RankDbHelper.TABLE
                        + " WHERE difficulty=? AND developer=?",
                new String[]{difficulty, developer ? "1" : "0"})) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }
}
