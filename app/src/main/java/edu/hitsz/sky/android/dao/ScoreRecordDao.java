package edu.hitsz.sky.android.dao;

import java.util.List;

/** Storage contract; the UI only depends on this interface, not on SQLite. */
public interface ScoreRecordDao {
    List<ScoreRecord> findAll(String difficulty, boolean developer);
    long insert(ScoreRecord record);
    boolean delete(long id);
    int count(String difficulty, boolean developer);
}
