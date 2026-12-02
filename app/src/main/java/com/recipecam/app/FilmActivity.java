package com.recipecam.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FilmActivity extends Activity {
    private static final int REQ_IMPORT = 7;

    private List<Recipe> recipes;
    private Recipe selected;
    private ImageView hero, heart;
    private TextView heroName, desc, tags, pill;
    private LinearLayout listCol;
    private final Map<String, List<View>> borders = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hidePill = new Runnable() {
        @Override public void run() { pill.setVisibility(View.GONE); }
    };
    private int[] scene;
    private static final int SW = 480, SH = 240;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        scene = SampleScene.render(SW, SH);
        recipes = RecipeStore.all(this);
        selected = RecipeStore.get(this, Prefs.recipeId(this));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // header
        FrameLayout header = new FrameLayout(this);
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        header.addView(back, new FrameLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52), Gravity.START | Gravity.CENTER_VERTICAL));
        TextView title = new TextView(this);
        title.setText("Select Film");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        col.addView(header, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));

        // hero
        FrameLayout heroBox = new FrameLayout(this);
        heroBox.setClipToOutline(true);
        final int hr = Ui.dp(this, 22);
        heroBox.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), hr); }
        });
        hero = new ImageView(this);
        hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroBox.addView(hero, new FrameLayout.LayoutParams(-1, -1));
        hero.setOnClickListener(v -> {
            if (!selected.tvGirl) return;
            android.content.SharedPreferences prefs = getSharedPreferences("tv_girl", MODE_PRIVATE);
            boolean blue = !prefs.getBoolean("solo_blue", true);
            prefs.edit().putBoolean("solo_blue", blue).apply();
            Toast.makeText(FilmActivity.this, "Solo tint: " + (blue ? "BLUE" : "PINK"), Toast.LENGTH_SHORT).show();
        });
        View grad = new View(this);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x00000000, 0xDD000000});
        grad.setBackground(gd);
        heroBox.addView(grad, new FrameLayout.LayoutParams(-1, Ui.dp(this, 120), Gravity.BOTTOM));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 10), Ui.dp(this, 12));
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(Ui.stroke(0xFF9C27B0, Ui.dp(this, 2), Ui.dp(this, 12)));
        ImageView ic = new ImageView(this);
        ic.setImageResource(R.drawable.ic_film);
        ic.setColorFilter(0xFF9C27B0);
        ic.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        iconBox.addView(ic, new FrameLayout.LayoutParams(-1, -1));
        titleRow.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
        heroName = new TextView(this);
        heroName.setTextColor(Color.WHITE);
        heroName.setTextSize(24);
        heroName.setTypeface(Typeface.DEFAULT_BOLD);
        heroName.setSingleLine(true);
        heroName.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);
        nlp.leftMargin = Ui.dp(this, 12);
        titleRow.addView(heroName, nlp);
        heart = new ImageView(this);
        heart.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        heart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleFav(); }
        });
        titleRow.addView(heart, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
        heroBox.addView(titleRow, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        int sw = getResources().getDisplayMetrics().widthPixels;
        int heroW = sw - Ui.dp(this, 32);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(heroW, heroW / 2);
        hlp.leftMargin = Ui.dp(this, 16);
        hlp.rightMargin = Ui.dp(this, 16);
        col.addView(heroBox, hlp);

        desc = new TextView(this);
        desc.setTextColor(0xFFDDDDDD);
        desc.setTextSize(16);
        desc.setMaxLines(2);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), 0);
        col.addView(desc, new LinearLayout.LayoutParams(-1, -2));

        tags = new TextView(this);
        tags.setTextColor(0xFF8A8A8A);
        tags.setTextSize(15);
        tags.setSingleLine(true);
        tags.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 14));
        col.addView(tags, new LinearLayout.LayoutParams(-1, -2));

        View divider = new View(this);
        divider.setBackgroundColor(0xFF2E2E2E);
        col.addView(divider, new LinearLayout.LayoutParams(-1, Ui.dp(this, 1)));

        // list + import
        FrameLayout listFrame = new FrameLayout(this);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(0, Ui.dp(this, 36), 0, Ui.dp(this, 24));
        sv.addView(listCol, new ViewGroup.LayoutParams(-1, -2));
        listFrame.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        TextView imp = new TextView(this);
        imp.setText("+  Import");
        imp.setTextColor(Color.WHITE);
        imp.setTextSize(16);
        imp.setTypeface(Typeface.DEFAULT_BOLD);
        imp.setGravity(Gravity.CENTER);
        imp.setPadding(Ui.dp(this, 22), 0, Ui.dp(this, 22), 0);
        imp.setBackground(Ui.round(0xFF2196F3, Ui.dp(this, 22)));
        imp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                startActivityForResult(i, REQ_IMPORT);
            }
        });
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(-2, Ui.dp(this, 44), Gravity.TOP | Gravity.END);
        ilp.topMargin = Ui.dp(this, 4);
        ilp.rightMargin = Ui.dp(this, 16);
        listFrame.addView(imp, ilp);
        col.addView(listFrame, new LinearLayout.LayoutParams(-1, 0, 1f));

        // apply
        TextView apply = new TextView(this);
        apply.setText("APPLY");
        apply.setTextColor(0xFF1A1A1A);
        apply.setTextSize(22);
        apply.setTypeface(Typeface.DEFAULT_BOLD);
        apply.setLetterSpacing(0.15f);
        apply.setGravity(Gravity.CENTER);
        apply.setBackground(Ui.round(Ui.GOLD, Ui.dp(this, 14)));
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Prefs.setRecipeId(FilmActivity.this, selected.id);
                finish();
            }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 60));
        alp.setMargins(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 16));
        col.addView(apply, alp);

        // pill
        pill = new TextView(this);
        pill.setTextColor(Color.WHITE);
        pill.setTextSize(18);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setCompoundDrawablePadding(Ui.dp(this, 12));
        pill.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 26), 0);
        pill.setBackground(Ui.round(0xEE2A2A2A, Ui.dp(this, 30)));
        pill.setVisibility(View.GONE);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-2, Ui.dp(this, 58), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        plp.bottomMargin = Ui.dp(this, 96);
        root.addView(pill, plp);

        setContentView(root);
        buildList();
        updateHero();
    }

    private boolean isFav(Recipe r) { return Prefs.favs(this).contains(r.id); }

    private void toggleFav() {
        Set<String> f = Prefs.favs(this);
        if (!f.remove(selected.id)) f.add(selected.id);
        Prefs.setFavs(this, f);
        buildList();
        updateHero();
    }

    private void buildList() {
        listCol.removeAllViews();
        borders.clear();
        Set<String> favs = Prefs.favs(this);
        List<Recipe> fav = new ArrayList<>();
        for (Recipe r : recipes) if (favs.contains(r.id)) fav.add(r);
        if (!fav.isEmpty()) addSection("FAVORITES", fav);
        for (Recipe.Cat c : Recipe.Cat.values()) {
            List<Recipe> l = new ArrayList<>();
            for (Recipe r : recipes) if (r.cat == c) l.add(r);
            if (!l.isEmpty()) addSection(c.label, l);
        }
        refreshBorders();
    }

    private void addSection(String title, List<Recipe> list) {
        TextView h = new TextView(this);
        h.setText(title);
        h.setTextColor(0xFF8A8A8A);
        h.setTextSize(17);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setLetterSpacing(0.08f);
        h.setPadding(Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 10));
        listCol.addView(h, new LinearLayout.LayoutParams(-2, -2));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
        for (Recipe r : list) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 64));
            lp.rightMargin = Ui.dp(this, 12);
            row.addView(makeChip(r), lp);
        }
        hs.addView(row, new ViewGroup.LayoutParams(-2, -2));
        listCol.addView(hs, new LinearLayout.LayoutParams(-1, -2));
    }

    private View makeChip(final Recipe r) {
        FrameLayout f = new FrameLayout(this);
        final int rad = Ui.dp(this, 14);
        f.setBackground(Ui.round(Ui.CHIP, rad));
        f.setClipToOutline(true);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad); }
        });
        f.setMinimumWidth(Ui.dp(this, 120));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 16), Ui.dp(this, 4));
        ImageView ic = new ImageView(this);
        ic.setImageResource(R.drawable.ic_film);
        LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22));
        iclp.rightMargin = Ui.dp(this, 10);
        row.addView(ic, iclp);
        TextView t = new TextView(this);
        t.setText(r.shortName);
        t.setTextColor(Color.WHITE);
        t.setTextSize(17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        row.addView(t, new LinearLayout.LayoutParams(-2, -2));
        f.addView(row, new FrameLayout.LayoutParams(-2, -1));

        View stripe = new View(this);
        stripe.setBackgroundColor(r.accent);
        f.addView(stripe, new FrameLayout.LayoutParams(-1, Ui.dp(this, 4), Gravity.BOTTOM));

        View border = new View(this);
        border.setBackground(Ui.stroke(Ui.PURPLE, Ui.dp(this, 3), rad));
        border.setVisibility(View.INVISIBLE);
        f.addView(border, new FrameLayout.LayoutParams(-1, -1));
        List<View> l = borders.get(r.id);
        if (l == null) { l = new ArrayList<>(); borders.put(r.id, l); }
        l.add(border);

        f.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { select(r); }
        });
        if (r.customLut != null) {
            f.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) { confirmDelete(r); return true; }
            });
        }
        return f;
    }

    private void confirmDelete(final Recipe r) {
        new AlertDialog.Builder(this)
                .setMessage("Delete " + r.name + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        RecipeStore.delete(FilmActivity.this, r);
                        Set<String> f = Prefs.favs(FilmActivity.this);
                        if (f.remove(r.id)) Prefs.setFavs(FilmActivity.this, f);
                        recipes = RecipeStore.all(FilmActivity.this);
                        if (selected.id.equals(r.id)) selected = RecipeLibrary.byId("classic_chrome");
                        buildList();
                        updateHero();
                    }
                }).show();
    }

    private void refreshBorders() {
        for (Map.Entry<String, List<View>> e : borders.entrySet()) {
            boolean on = e.getKey().equals(selected.id);
            for (View v : e.getValue()) v.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private void select(Recipe r) {
        selected = r;
        refreshBorders();
        updateHero();
        pill.setText(r.filmLabel());
        pill.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_film, 0, 0, 0);
        pill.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hidePill);
        handler.postDelayed(hidePill, 2000);
    }

    private void updateHero() {
        heroName.setText(selected.name);
        desc.setText(selected.desc);
        tags.setText(selected.tags);
        heart.setImageResource(isFav(selected) ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
        if (isFav(selected)) heart.clearColorFilter(); else heart.setColorFilter(Color.WHITE);
        int[] px = scene.clone();
        if (selected.tvGirl) {
            // Illustrative split-tone swatch only; actual capture uses person masks.
            for (int y = 0; y < SH; y++) for (int x = 0; x < SW; x++) {
                int i = y * SW + x, p = px[i];
                float lum = (0.2126f * ((p >> 16) & 255) + 0.7152f * ((p >> 8) & 255) + 0.0722f * (p & 255)) / 255f;
                float shade = (float)Math.pow(lum, 0.82);
                px[i] = x < SW / 2 ? Color.rgb((int)(shade * 5), (int)(shade * 70), (int)(shade * 255))
                        : Color.rgb((int)(shade * 255), (int)(shade * 8), (int)(shade * 145));
            }
        } else {
            Lut.forRecipe(selected).apply(px, 0, px.length);
        }
        float amp = selected.grain == 1 ? 0.022f : (selected.grain == 2 ? 0.045f : 0f);
        if (amp > 0f) Grain.apply(px, SW, 0, SH, amp, selected.grainLarge ? 2.5f : 1.3f, 5);
        hero.setImageBitmap(Bitmap.createBitmap(px, SW, SH, Bitmap.Config.ARGB_8888));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMPORT && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try {
                Recipe r = RecipeStore.importCube(this, u);
                recipes = RecipeStore.all(this);
                selected = r;
                buildList();
                updateHero();
                Toast.makeText(this, "Imported " + r.name, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Bad .cube file (need 3D LUT)", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
