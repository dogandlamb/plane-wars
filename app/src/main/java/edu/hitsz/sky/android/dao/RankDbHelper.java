package edu.hitsz.sky.android.dao;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Creates and upgrades the local rank.db database inside the app sandbox. */
public final class RankDbHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "rank.db";
    public static final int DB_VERSION = 1;
    public static final String TABLE = "rank";

    public RankDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "name TEXT NOT NULL,"
                + "score INTEGER NOT NULL,"
                + "stage INTEGER NOT NULL,"
                + "difficulty TEXT NOT NULL,"
                + "mode TEXT NOT NULL,"
                + "date TEXT,"
                + "time INTEGER NOT NULL,"
                + "developer INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_rank_order ON " + TABLE
                + " (difficulty, developer, score DESC, time DESC)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }
}
