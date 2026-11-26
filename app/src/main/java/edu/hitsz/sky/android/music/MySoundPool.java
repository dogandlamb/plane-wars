package edu.hitsz.sky.android.music;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import edu.hitsz.aircraftwar.R;

/** SoundPool-based short effect manager used for shots, hits, pickups and endings. */
public final class MySoundPool implements AutoCloseable {
    public static final int SHOT = 0, HIT = 1, EXPLOSION = 2, PICKUP = 3, SKILL = 4, WIN = 5, FAIL = 6;
    private static final String TAG = "SkySound";
    private static final int[] EFFECTS = {
            R.raw.shot, R.raw.hit, R.raw.explosion, R.raw.pickup,
            R.raw.skill, R.raw.win, R.raw.fail};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
    private final SoundPool pool = new SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attributes)
            .build();
    private final int[] ids = new int[EFFECTS.length];
    private final long[] lastEffect = new long[EFFECTS.length];
    private final Set<Integer> loaded = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;
    private volatile float volume = .8f;

    public MySoundPool(Context context) {
        Context app = context.getApplicationContext();
        pool.setOnLoadCompleteListener((soundPool, id, status) -> {
            if (status == 0) loaded.add(id);
        });
        for (int i = 0; i < EFFECTS.length; i++) {
            ids[i] = pool.load(app, EFFECTS[i], 1);
        }
    }

    public void setVolume(float value) {
        volume = Math.max(0f, Math.min(1f, value));
    }

    public void play(int effect) {
        if (effect < 0 || effect >= EFFECTS.length || closed) return;
        onMain(() -> {
            if (closed) return;
            long now = SystemClock.uptimeMillis();
            long interval = effect == SHOT ? 95 : 55;
            if (now - lastEffect[effect] < interval) return;
            int id = ids[effect];
            if (id == 0 || !loaded.contains(id)) return;
            lastEffect[effect] = now;
            pool.play(id, volume, volume, effect == SHOT ? 1 : 2, 0, 1f);
        });
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        onMain(() -> {
            pool.release();
            loaded.clear();
            Log.d(TAG, "SoundPool released");
        });
    }

    private void onMain(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else main.post(task);
    }
}
