package edu.hitsz.sky.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import edu.hitsz.aircraftwar.R;

/** Decodes every sprite from res/drawable exactly once, then shares the bitmaps. */
final class ImageManager {
    private final Bitmap hero;
    private final Bitmap mob;
    private final Bitmap elite;
    private final Bitmap elitePlus;
    private final Bitmap elitePro;
    private final Bitmap boss;
    private final Bitmap bulletHero;
    private final Bitmap bulletEnemy;

    ImageManager(Context context) {
        Context app = context.getApplicationContext();
        hero = decode(app, R.drawable.hero);
        mob = decode(app, R.drawable.enemy_mob);
        elite = decode(app, R.drawable.enemy_elite);
        elitePlus = decode(app, R.drawable.enemy_elite_plus);
        elitePro = decode(app, R.drawable.enemy_elite_pro);
        boss = decode(app, R.drawable.boss);
        bulletHero = decode(app, R.drawable.bullet_hero);
        bulletEnemy = decode(app, R.drawable.bullet_enemy);
    }

    Bitmap hero() { return hero; }
    Bitmap boss() { return boss; }

    Bitmap enemy(int kind) {
        switch (kind) {
            case 1: return elite;
            case 2: return elitePlus;
            case 3: return elitePro;
            case 4: return boss;
            case 5: return elitePro;
            default: return mob;
        }
    }

    Bitmap bullet(boolean hostile) { return hostile ? bulletEnemy : bulletHero; }

    private static Bitmap decode(Context context, int resource) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeResource(context.getResources(), resource, options);
    }
}
