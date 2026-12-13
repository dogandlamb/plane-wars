package edu.hitsz.sky.android;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import edu.hitsz.sky.core.Difficulty;
import edu.hitsz.sky.core.StageCatalog;

/**
 * Standalone difficulty screen, opened from the stage list with an {@link Intent}.
 *
 * <p>The lab asks for a difficulty page and for {@code Intent} based navigation with data passing,
 * so this screen is a real Activity: it receives the stage and the current difficulty through
 * extras, and returns the picked difficulty through {@code setResult}. {@link MainActivity} reads
 * the result in {@code onActivityResult} and starts the match.</p>
 */
public final class DifficultyActivity extends Activity {
    public static final String EXTRA_STAGE = "stage";
    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String RESULT_DIFFICULTY = "difficulty";

    private static final int INK = 0xFF26384A, CREAM = 0xFFF8F3E8, RED = 0xFFEF5B4C,
            BLUE = 0xFF2E7FD1, MUTED = 0xFF73818B, PALE = 0xFFE6EBDD;

    private GamePreferences preferences;
    private int stage = 1;
    private Difficulty chosen = Difficulty.NORMAL;
    private final Button[] options = new Button[Difficulty.values().length];
    private TextView summary;
    private Button start;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = new GamePreferences(this);
        Intent intent = getIntent();
        stage = intent.getIntExtra(EXTRA_STAGE, 1);
        if (stage < 1 || stage > 6) stage = 1;
        chosen = parse(intent.getStringExtra(EXTRA_DIFFICULTY), preferences.difficulty());
        setContentView(build());
        paint();
    }

    private static Difficulty parse(String name, Difficulty fallback) {
        if (name == null) return fallback;
        try {
            return Difficulty.valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private ScrollView build() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(CREAM);
        page.setPadding(dp(22), dp(20), dp(22), dp(28));

        page.addView(text("选择难度", 30, INK, true));
        page.addView(text(stageLine(), 14, MUTED, false), gap(6));

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.VERTICAL);
        Difficulty[] values = Difficulty.values();
        for (int index = 0; index < values.length; index++) {
            final Difficulty difficulty = values[index];
            Button option = button(difficulty.label, Color.WHITE, INK, () -> {
                chosen = difficulty;
                paint();
            });
            option.setContentDescription("难度：" + difficulty.label);
            options[index] = option;
            cards.addView(option, gap(index == 0 ? 16 : 10));
            cards.addView(text(describe(difficulty), 12, MUTED, false), gap(4));
        }
        page.addView(cards);

        summary = text("", 13, MUTED, false);
        page.addView(summary, gap(18));

        start = button("开始游戏", BLUE, Color.WHITE, this::finishWithChoice);
        page.addView(start, gap(14));
        page.addView(button("返回关卡", PALE, INK, () -> {
            setResult(RESULT_CANCELED);
            finish();
        }), gap(10));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        return scroll;
    }

    private String stageLine() {
        String title = StageCatalog.get(stage).title;
        return (stage == 6 ? "番外 · " : "第 " + stage + " 关 · ") + title;
    }

    private static String describe(Difficulty difficulty) {
        return String.format(java.util.Locale.ROOT, "敌机生命 ×%.2f · 伤害 ×%.2f · 节奏 ×%.2f",
                difficulty.healthScale, difficulty.damageScale, difficulty.paceScale);
    }

    private void paint() {
        Difficulty[] values = Difficulty.values();
        for (int index = 0; index < values.length; index++) {
            boolean selected = values[index] == chosen;
            Button option = options[index];
            if (option == null) continue;
            option.setTextColor(selected ? Color.WHITE : INK);
            GradientDrawable fill = new GradientDrawable();
            fill.setColor(selected ? BLUE : Color.WHITE);
            fill.setCornerRadius(dp(18));
            option.setBackground(fill);
        }
        boolean unlocked = StageCatalog.available(stage, preferences.unlocked(chosen), preferences.developer());
        start.setEnabled(true);
        if (!unlocked) {
            summary.setText("「" + chosen.label + "」下这一关还没解锁，先把前面的关卡打通。");
        } else {
            summary.setText("当前选择：" + chosen.label + " · " + describe(chosen));
        }
    }

    private void finishWithChoice() {
        if (!StageCatalog.available(stage, preferences.unlocked(chosen), preferences.developer())) return;
        Intent result = new Intent();
        result.putExtra(EXTRA_STAGE, stage);
        result.putExtra(RESULT_DIFFICULTY, chosen.name());
        setResult(RESULT_OK, result);
        finish();
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setGravity(Gravity.START);
        label.setTypeface(android.graphics.Typeface.create(bold ? "sans-serif-medium" : "sans-serif",
                android.graphics.Typeface.NORMAL));
        return label;
    }

    private Button button(String title, int color, int textColor, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextSize(17);
        button.setTextColor(textColor);
        button.setMinHeight(dp(56));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(dp(18));
        button.setBackground(fill);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        return params;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}