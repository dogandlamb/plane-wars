package edu.hitsz.sky.android;

import android.content.Context;
import android.content.SharedPreferences;

import edu.hitsz.sky.android.music.MyMediaPlayer;
import edu.hitsz.sky.android.music.MySoundPool;

/**
 * Facade over the two audio components required by the course:
 * MediaPlayer for background music and SoundPool for short effects.
 */
public final class SoundRack implements AutoCloseable {
    public static final int SHOT = MySoundPool.SHOT;
    public static final int HIT = MySoundPool.HIT;
    public static final int EXPLOSION = MySoundPool.EXPLOSION;
    public static final int PICKUP = MySoundPool.PICKUP;
    public static final int SKILL = MySoundPool.SKILL;
    public static final int WIN = MySoundPool.WIN;
    public static final int FAIL = MySoundPool.FAIL;

    private final GamePreferences preferences;
    private final MyMediaPlayer music;
    private final MySoundPool effects;
    private final SharedPreferences.OnSharedPreferenceChangeListener volumeListener =
            (store, key) -> refresh();

    public SoundRack(Context context, GamePreferences preferences) {
        this.preferences = preferences;
        music = new MyMediaPlayer(context);
        effects = new MySoundPool(context);
        preferences.listen(volumeListener);
        refresh();
    }

    public void startMusic(boolean boss) {
        music.startMusic(boss);
        refresh();
    }

    public void pauseMusic() { music.pauseMusic(); }
    public void resumeMusic() { music.resumeMusic(); }
    public void nextTrack() { music.nextTrack(); }
    public void previousTrack() { music.previousTrack(); }
    public String trackName() { return music.trackName(); }

    public void refresh() {
        music.setVolume(preferences.muted() ? 0 : preferences.bgmVolume());
        effects.setVolume(preferences.sfxVolume());
    }

    public void play(int effect) {
        if (preferences.muted()) return;
        effects.play(effect);
    }

    @Override public void close() {
        preferences.stopListening(volumeListener);
        music.close();
        effects.close();
    }
}
