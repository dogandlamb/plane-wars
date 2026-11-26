package edu.hitsz.sky.android.music;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import edu.hitsz.aircraftwar.R;

/** MediaPlayer-based background music manager used by the game screens. */
public final class MyMediaPlayer implements AutoCloseable {
    private static final String TAG = "SkyMusic";
    private static final int[] TRACKS = {
            R.raw.music_0, R.raw.music_1, R.raw.music_boss,
            R.raw.music_travelers_encore, R.raw.music_hopes_and_dreams, R.raw.music_undertale};
    private static final String[] NAMES = {
            "海风来信", "云上追逐", "运输舰出发",
            "Travelers’ Encore", "Hopes and Dreams（五周年混音）", "Undertale"};

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build();
    private MediaPlayer player;
    private boolean wantsMusic, bossActive;
    private int selectedTrack, playingTrack = -1;
    private float volume = .65f;
    private volatile boolean closed;

    public MyMediaPlayer(Context context) {
        this.context = context.getApplicationContext();
    }

    public void startMusic(boolean boss) {
        onMain(() -> {
            if (closed) return;
            wantsMusic = true;
            int target = boss ? 2 : selectedTrack;
            bossActive = boss;
            if (player == null || playingTrack != target) loadTrack(target);
            else startIfReady();
        });
    }

    public void pauseMusic() {
        onMain(() -> {
            wantsMusic = false;
            if (player != null && player.isPlaying()) player.pause();
        });
    }

    public void resumeMusic() {
        onMain(() -> {
            if (closed) return;
            wantsMusic = true;
            if (player == null) loadTrack(selectedTrack);
            else startIfReady();
        });
    }

    public void nextTrack() { chooseTrack(1); }
    public void previousTrack() { chooseTrack(-1); }

    public String trackName() {
        int index = bossActive ? 2 : selectedTrack;
        if (playingTrack >= 0 && playingTrack < NAMES.length && !bossActive) index = playingTrack;
        return NAMES[Math.max(0, Math.min(NAMES.length - 1, index))];
    }

    public void setVolume(float value) {
        volume = Math.max(0f, Math.min(1f, value));
        onMain(() -> { if (player != null) player.setVolume(volume, volume); });
    }

    private void chooseTrack(int step) {
        onMain(() -> {
            if (closed) return;
            selectedTrack = (selectedTrack + step + TRACKS.length) % TRACKS.length;
            bossActive = false;
            wantsMusic = true;
            loadTrack(selectedTrack);
        });
    }

    private void loadTrack(int index) {
        releasePlayer();
        playingTrack = index;
        MediaPlayer next = MediaPlayer.create(context, TRACKS[index], attributes,
                AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (next == null) {
            playingTrack = -1;
            Log.w(TAG, "Music resource unavailable: " + index);
            return;
        }
        next.setLooping(true);
        next.setVolume(volume, volume);
        next.setOnErrorListener((failed, what, extra) -> {
            Log.w(TAG, "Music playback error: " + what + "/" + extra);
            if (failed == player) releasePlayer();
            return true;
        });
        player = next;
        startIfReady();
    }

    private void startIfReady() {
        if (!closed && wantsMusic && player != null && !player.isPlaying()) {
            player.start();
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.stop(); } catch (IllegalStateException ignored) { }
            player.setOnErrorListener(null);
            player.release();
            player = null;
        }
        playingTrack = -1;
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        onMain(() -> {
            wantsMusic = false;
            releasePlayer();
        });
    }

    private void onMain(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else main.post(task);
    }
}
