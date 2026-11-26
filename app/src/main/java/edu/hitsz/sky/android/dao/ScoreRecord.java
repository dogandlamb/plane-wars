package edu.hitsz.sky.android.dao;

/** One leaderboard row stored in SQLite. */
public final class ScoreRecord {
    public final long id;
    public final String name;
    public final int score;
    public final int stage;
    public final String difficulty;
    public final String mode;
    public final String date;
    public final long time;
    public final boolean developer;

    public ScoreRecord(long id, String name, int score, int stage, String difficulty,
                       String mode, String date, long time, boolean developer) {
        this.id = id;
        this.name = name;
        this.score = score;
        this.stage = stage;
        this.difficulty = difficulty;
        this.mode = mode;
        this.date = date;
        this.time = time;
        this.developer = developer;
    }

    public ScoreRecord(String name, int score, int stage, String difficulty,
                       String mode, String date, long time, boolean developer) {
        this(0, name, score, stage, difficulty, mode, date, time, developer);
    }
}
