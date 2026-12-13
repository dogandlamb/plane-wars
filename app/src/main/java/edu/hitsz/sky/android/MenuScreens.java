package edu.hitsz.sky.android;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;

import edu.hitsz.aircraftwar.R;
import edu.hitsz.sky.core.Difficulty;
import edu.hitsz.sky.core.Mode;
import edu.hitsz.sky.core.StageCatalog;

/** Native, scrollable menu screens. Activities own navigation and session lifetime. */
public final class MenuScreens {
    public interface Actions {
        void showHome();
        void showCampaign();
        void showOnline();
        void showSettings();
        void showScores();
        void startSolo(int stage, Difficulty difficulty, boolean endless);
        void replayStory(int stage);
        void showRadio();
        void openDifficulty(int stage);
        void uploadBestScore();
        void showCloudRanks();
    }

    private static final int CREAM = AircraftArt.CREAM, INK = AircraftArt.INK, RED = AircraftArt.RED;
    private static final int BLUE = AircraftArt.BLUE, GREEN = AircraftArt.GREEN, MUTED = 0xFF73818B;
    private final Context context;
    private final GamePreferences preferences;
    private final Actions actions;
    private boolean developerScores;

    public MenuScreens(Context context, GamePreferences preferences, Actions actions) {
        this.context = context; this.preferences = preferences; this.actions = actions;
    }

    public View home() {
        LinearLayout page = page();
        TextView stamp = text("AIRCRAFT WAR  /  2026", 12, MUTED, true);
        stamp.setLetterSpacing(.12f);
        page.addView(stamp);
        page.addView(text("飞机大战", 38, INK, true), gap(10));
        page.addView(text("经典竖版射击 · 5 关战役", 15, MUTED, false), gap(6));
        page.addView(new HomeSky(context), new LinearLayout.LayoutParams(-1, dp(206)));
        page.addView(button("开始游戏", RED, Color.WHITE, actions::showCampaign), gap(8));
        LinearLayout pair = row();
        pair.addView(button("双人联机", BLUE, INK, actions::showOnline), weighted(1, 0));
        pair.addView(button("无尽模式", 0xFFE6EBDD, INK,
                () -> actions.startSolo(1, preferences.difficulty(), true)), weighted(1, 10));
        page.addView(pair, gap(10));
        LinearLayout links = row();
        links.addView(button("排行榜", Color.WHITE, INK, actions::showScores), weighted(1, 0));
        links.addView(button("设置", Color.WHITE, INK, actions::showSettings), weighted(1, 10));
        page.addView(links, gap(10));
        page.addView(button("音乐", 0xFFE6EBDD, INK, actions::showRadio), gap(10));
        TextView footer = text(preferences.developer() ? "开发者模式已开启"
                : "拖动移动 · 自动开火 · 点击技能", 12, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        page.addView(footer, gap(22));
        return scroll(page);
    }

    public View campaign() {
        LinearLayout page = headedPage("选择关卡", "共 5 关，通关后解锁下一关。");
        page.addView(difficultyPicker(actions::showCampaign), gap(18));
        Difficulty difficulty = preferences.difficulty();
        int unlocked = preferences.unlocked(difficulty);
        String[] descriptions = {"击落敌机，守住港口。", "穿过侧风，清理敌机。", "避开电云，坚持 60 秒。",
                "攻击护盾的发光弱点。", "击败运输舰。"};
        for (int stage = 1; stage <= 5; stage++) {
            StageCatalog.Stage data = StageCatalog.get(stage);
            boolean available = StageCatalog.available(stage, unlocked, preferences.developer());
            LinearLayout card = card();
            LinearLayout heading = row();
            TextView number = text(String.format(java.util.Locale.ROOT, "%02d", stage), 25,
                    available ? RED : MUTED, true);
            heading.addView(number, new LinearLayout.LayoutParams(dp(50), -2));
            LinearLayout names = column();
            names.addView(text(data.title, 20, available ? INK : MUTED, true));
            names.addView(text(descriptions[stage - 1], 13, MUTED, false), gap(4));
            heading.addView(names, weighted(1, 0));
            card.addView(heading);
            if (preferences.cleared(stage, difficulty)) {
                card.addView(text("已通关", 12, GREEN, true), gap(10));
            }
            final int selected = stage;
            LinearLayout controls = row();
            Button enter = button(available ? "开始" : "未解锁", available ? BLUE : 0xFFE2E4DF,
                    available ? INK : MUTED, () -> actions.openDifficulty(selected));
            enter.setEnabled(available);
            controls.addView(enter, weighted(1.5f, 0));
            if (available) controls.addView(button("剧情", CREAM, INK,
                    () -> actions.replayStory(selected)), weighted(1, 8));
            card.addView(controls, gap(12));
            page.addView(card, gap(12));
        }
        {
            LinearLayout extra = card();
            extra.addView(text("番外：机库夜班", 20, INK, true));
            extra.addView(text("守住监控，坚持到早上 6 点。", 14, MUTED, false), gap(6));
            extra.addView(button("开始值班", GREEN, INK,
                    () -> actions.startSolo(6, difficulty, false)), gap(12));
            extra.addView(button("剧情", CREAM, INK, () -> actions.replayStory(6)), gap(8));
            page.addView(extra, gap(12));
        }
        return scroll(page);
    }

    public View settings() {
        LinearLayout page = headedPage("设置", "调整声音和操作。");
        LinearLayout sound = card();
        sound.addView(text("声音", 19, INK, true));
        sound.addView(toggle("静音", preferences.muted(), preferences::setMuted), gap(8));
        addVolume(sound, "音乐", preferences.bgmVolume(), preferences::setBgmVolume);
        addVolume(sound, "音效", preferences.sfxVolume(), preferences::setSfxVolume);
        page.addView(sound, gap(20));
        LinearLayout feel = card();
        feel.addView(text("操作与画面", 19, INK, true));
        feel.addView(toggle("震动反馈", preferences.vibration(), preferences::setVibration), gap(8));
        feel.addView(toggle("丰富特效", preferences.effects(), preferences::setEffects));
        feel.addView(text("关闭后减少粒子和震屏。", 12, MUTED, false));
        page.addView(feel, gap(12));
        LinearLayout developer = card();
        developer.addView(toggle("开发者模式", preferences.developer(), preferences::setDeveloper));
        developer.addView(text("可选任意关卡，生命和技能无限。", 13, MUTED, false), gap(4));
        developer.addView(text("开发者成绩单独记录，联机时全房间生效。", 12, MUTED, false), gap(8));
        page.addView(developer, gap(12));
        LinearLayout cloud = card();
        cloud.addView(text("云排行榜", 19, INK, true));
        cloud.addView(text("填写服务端地址，例如 192.168.1.8:8080；模拟器用 10.0.2.2:8080。", 12, MUTED, false), gap(4));
        EditText server = new EditText(context);
        server.setSingleLine(true);
        server.setTextSize(16);
        server.setText(preferences.cloudServer());
        server.setContentDescription("云排行榜服务器地址");
        server.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            public void onTextChanged(CharSequence text, int start, int before, int count) { }
            public void afterTextChanged(Editable text) { preferences.setCloudServer(text.toString()); }
        });
        cloud.addView(server, gap(8));
        page.addView(cloud, gap(12));
        TextView credit = text("飞机大战 · 原创图形与音乐", 12, MUTED, false);
        credit.setGravity(Gravity.CENTER);
        page.addView(credit, gap(24));
        return scroll(page);
    }

    public View scores() {
        LinearLayout page = (LinearLayout) LayoutInflater.from(context)
                .inflate(R.layout.screen_scores, null);
        LinearLayout header = page.findViewById(R.id.rank_header);
        addHeader(header, "排行榜", "按得分从高到低排列。");
        header.addView(difficultyPicker(actions::showScores), gap(18));

        LinearLayout tabs = row();
        tabs.addView(button("正常成绩", developerScores ? Color.WHITE : BLUE, INK, () -> {
            developerScores = false; actions.showScores();
        }), weighted(1, 0));
        tabs.addView(button("开发者成绩", developerScores ? BLUE : Color.WHITE, INK, () -> {
            developerScores = true; actions.showScores();
        }), weighted(1, 8));
        header.addView(tabs, gap(10));

        LinearLayout cloud = row();
        cloud.addView(button("云端排行榜", 0xFFE6EBDD, INK, actions::showCloudRanks), weighted(1, 0));
        cloud.addView(button("上传最高分", 0xFFE6EBDD, INK, actions::uploadBestScore), weighted(1, 8));
        header.addView(cloud, gap(10));
        header.addView(text("云服务器：" + preferences.cloudServer() + "（可在设置中修改）", 12, MUTED, false), gap(8));

        Difficulty difficulty = preferences.difficulty();
        final boolean dev = developerScores;
        List<GamePreferences.Record> records = preferences.records(difficulty, dev);
        if (records.isEmpty()) {
            header.addView(text("还没有记录，先玩一局吧。", 15, MUTED, false), gap(20));
        }
        ListView list = page.findViewById(R.id.lv_rank);
        list.setAdapter(new RankAdapter(context, records, position -> {
            preferences.deleteRecord(difficulty, dev, position);
            actions.showScores();
        }));
        return page;
    }

    private View difficultyPicker(Runnable refresh) {
        LinearLayout picker = row();
        for (Difficulty difficulty : Difficulty.values()) {
            boolean selected = preferences.difficulty() == difficulty;
            Button button = button(difficulty.label, selected ? INK : Color.WHITE,
                    selected ? Color.WHITE : INK, () -> {
                        preferences.setDifficulty(difficulty); refresh.run();
                    });
            picker.addView(button, weighted(1, difficulty.ordinal() == 0 ? 0 : 8));
        }
        return picker;
    }

    private LinearLayout headedPage(String title, String subtitle) {
        LinearLayout page = page();
        addHeader(page, title, subtitle);
        return page;
    }

    private void addHeader(LinearLayout parent, String title, String subtitle) {
        Button back = button("‹  返回", CREAM, INK, actions::showHome);
        LinearLayout.LayoutParams backSize = new LinearLayout.LayoutParams(dp(96), dp(48));
        parent.addView(back, backSize);
        parent.addView(text(title, 30, INK, true), gap(12));
        parent.addView(text(subtitle, 14, MUTED, false), gap(6));
    }

    private void addVolume(LinearLayout parent, String title, float value, FloatSetter setter) {
        TextView label = text(title + "  " + Math.round(value * 100) + "%", 14, INK, false);
        parent.addView(label, gap(12));
        SeekBar bar = new SeekBar(context);
        bar.setMax(100); bar.setProgress(Math.round(value * 100));
        bar.setProgressTintList(ColorStateList.valueOf(BLUE));
        bar.setThumbTintList(ColorStateList.valueOf(INK));
        bar.setContentDescription(title + "音量");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) { setter.set(progress / 100f); label.setText(title + "  " + progress + "%"); }
            }
            public void onStartTrackingTouch(SeekBar seekBar) { }
            public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private Switch toggle(String title, boolean checked, BooleanSetter setter) {
        Switch control = new Switch(context);
        control.setText(title); control.setTextColor(INK); control.setTextSize(16);
        control.setMinHeight(dp(52)); control.setChecked(checked);
        control.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{BLUE, 0xFFBBC5C5}));
        control.setOnCheckedChangeListener((button, value) -> setter.set(value));
        return control;
    }

    private View scroll(LinearLayout contents) {
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true); scroll.setBackgroundColor(CREAM);
        scroll.setClipToPadding(false); scroll.addView(contents);
        return scroll;
    }

    private LinearLayout page() {
        LinearLayout page = column();
        page.setPadding(dp(22), dp(20), dp(22), dp(28));
        return page;
    }

    private LinearLayout card() {
        LinearLayout card = column(); card.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE); background.setCornerRadius(dp(22));
        card.setBackground(background);
        return card;
    }

    private LinearLayout column() {
        LinearLayout result = new LinearLayout(context); result.setOrientation(LinearLayout.VERTICAL); return result;
    }

    private LinearLayout row() {
        LinearLayout result = new LinearLayout(context); result.setOrientation(LinearLayout.HORIZONTAL);
        result.setGravity(Gravity.CENTER_VERTICAL); return result;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView label = new TextView(context); label.setText(value); label.setTextSize(size); label.setTextColor(color);
        label.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        label.setLineSpacing(dp(3), 1f); return label;
    }

    private Button button(String title, int color, int textColor, Runnable action) {
        Button button = new Button(context);
        button.setText(title); button.setAllCaps(false); button.setTextSize(16); button.setTextColor(textColor);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinHeight(dp(56)); button.setMinimumHeight(dp(56));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable fill = new GradientDrawable(); fill.setColor(color); fill.setCornerRadius(dp(18));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), fill, null));
        button.setOnClickListener(view -> action.run()); return button;
    }

    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(top); return params;
    }

    private LinearLayout.LayoutParams weighted(float weight, int left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, weight); params.leftMargin = dp(left); return params;
    }

    private int dp(float value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
    private interface BooleanSetter { void set(boolean value); }
    private interface FloatSetter { void set(float value); }

    static String modeName(Mode mode) {
        switch (mode) {
            case COOP: return "合作";
            case VERSUS: return "对战";
            case ENDLESS: return "无尽";
            default: return "闯关";
        }
    }

    private final class HomeSky extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wing = new Path();
        private boolean attached;
        HomeSky(Context context) { super(context); setContentDescription("红色飞机"); }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); attached = true; invalidate(); }
        @Override protected void onDetachedFromWindow() { attached = false; super.onDetachedFromWindow(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scale = getWidth() / 360f;
            canvas.save(); canvas.scale(scale, scale);
            float h = getHeight() / scale;
            paint.setColor(0xFFD8EBE9); canvas.drawRoundRect(0, 14, 360, h - 12, 70, 70, paint);
            float t = preferences.effects() ? SystemClock.uptimeMillis() / 1000f : 0f;
            paint.setColor(0xFFFDFBF4);
            for (int i = 0; i < 5; i++) {
                float x = ((i * 101 + t * (8 + i)) % 440) - 40;
                float y = 45 + (i % 3) * 41;
                canvas.drawRoundRect(x, y, x + 70, y + 19, 12, 12, paint);
                canvas.drawCircle(x + 22, y - 1, 15, paint);
                canvas.drawCircle(x + 43, y - 3, 19, paint);
            }
            canvas.save(); canvas.translate(185, h * .48f + (float)Math.sin(t * 1.7f) * 6);
            canvas.rotate(-12 + (float)Math.sin(t) * 3);
            paint.setColor(0x18000000); canvas.drawOval(-72, 46, 85, 70, paint);
            paint.setColor(RED);
            wing.reset(); wing.moveTo(-13, -38); wing.lineTo(-95, 28); wing.quadTo(-94, 40, -76, 36);
            wing.lineTo(-7, 10); wing.close(); canvas.drawPath(wing, paint);
            wing.reset(); wing.moveTo(13, -38); wing.lineTo(95, 28); wing.quadTo(94, 40, 76, 36);
            wing.lineTo(7, 10); wing.close(); canvas.drawPath(wing, paint);
            paint.setColor(0xFFDF483F); canvas.drawRoundRect(-31, 36, 31, 50, 8, 8, paint);
            paint.setColor(0xFFF9F6E9); canvas.drawRoundRect(-19, -68, 19, 55, 20, 20, paint);
            paint.setColor(INK); canvas.drawRoundRect(-12, -39, 12, -9, 12, 12, paint);
            paint.setColor(BLUE); canvas.drawRoundRect(-7, -34, 7, -20, 7, 7, paint);
            paint.setColor(RED); canvas.drawRoundRect(-9, 24, 9, 64, 6, 6, paint);
            paint.setColor(INK); canvas.drawRoundRect(-32, -70, 32, -64, 3, 3, paint);
            canvas.restore(); canvas.restore();
            if (attached && isShown() && preferences.effects()) postInvalidateOnAnimation();
        }
    }
}
