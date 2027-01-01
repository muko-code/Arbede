package com.mukocode.arbede;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static android.view.ViewGroup.LayoutParams.*;

/** Spacious 3-column 16:9 map card grid shared by Normal, Creative, Tier, and Host screens. */
final class MapShelf extends BaseAdapter {
    static final class Item {
        final String map;
        final String title;
        final String badge;
        final boolean locked;
        final boolean won;
        final ArenaCatalog.TierArena tier;

        Item(String map, String title, String badge, boolean locked, boolean won, ArenaCatalog.TierArena tier) {
            this.map = map;
            this.title = title;
            this.badge = badge;
            this.locked = locked;
            this.won = won;
            this.tier = tier;
        }
    }

    private final TacticalPanel panel;
    private final ArenaCatalog catalog;
    private final List<Item> items = new ArrayList<>();
    private String selectedMap;
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String id, Bitmap bitmap) { return bitmap.getByteCount(); }
    };

    MapShelf(TacticalPanel panel, ArenaCatalog catalog) {
        this.panel = panel;
        this.catalog = catalog;
    }

    String selected() { return selectedMap; }

    void select(String map) {
        selectedMap = map;
        notifyDataSetChanged();
    }

    /** Populate with all unlocked maps matching the mode filter (-1 = all). */
    String filter(int mode, String preferred) {
        items.clear();
        for (String map : catalog.shelf(mode))
            items.add(new Item(map, catalog.displayName(map), null, false, false, null));
        selectedMap = preferred;
        boolean found = false;
        for (Item item : items) if (item.map.equals(selectedMap)) { found = true; break; }
        if (!found) selectedMap = items.isEmpty() ? null : items.get(0).map;
        notifyDataSetChanged();
        return selectedMap;
    }

    /** Populate with OpenArena single-player Tier arenas and their lock/completion state. */
    ArenaCatalog.TierArena loadTiers(ArenaCatalog.TierProgress progress, String preferred) {
        items.clear();
        ArenaCatalog.TierArena fallback = null, chosen = null;
        for (ArenaCatalog.TierArena arena : catalog.tiers) {
            boolean unlocked = progress.isUnlocked(arena, catalog.tiers);
            int rank = progress.bestRank(arena.num);
            boolean won = rank == 1;
            String badge;
            if (!unlocked) {
                badge = panel.text(R.string.arb_tier_locked);
            } else if (won) {
                badge = panel.text(R.string.arb_tier_won, rank);
            } else if ("training".equals(arena.special)) {
                badge = panel.text(R.string.arb_tier_training);
            } else if ("final".equals(arena.special)) {
                badge = panel.text(R.string.arb_tier_final);
            } else {
                badge = panel.text(R.string.arb_tier_label, arena.tier + 1);
            }
            items.add(new Item(arena.map, arena.title, badge, !unlocked, won, arena));
            if (unlocked && fallback == null) fallback = arena;
            if (unlocked && arena.map.equals(preferred)) chosen = arena;
        }
        ArenaCatalog.TierArena active = chosen != null ? chosen : fallback;
        selectedMap = active == null ? null : active.map;
        notifyDataSetChanged();
        return active;
    }

    @Override public int getCount() { return items.size(); }
    @Override public Item getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }

    private final class FrameOverlay extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        boolean selected, locked;

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float stroke = selected ? panel.dp(2) : panel.dp(1);
            float half = stroke * 0.5f;
            float r = panel.dp(8);
            rect.set(b.left + half, b.top + half, b.right - half, b.bottom - half);
            paint.setStyle(Paint.Style.STROKE);
            if (selected) {
                paint.setColor(0x44e88a2e);
                paint.setStrokeWidth(panel.dp(4));
                c.drawRoundRect(rect, r, r, paint);
                paint.setColor(TacticalPanel.AMBER);
                paint.setStrokeWidth(stroke);
            } else {
                paint.setColor(locked ? 0x33c8cfd8 : 0x77c8cfd8);
                paint.setStrokeWidth(stroke);
            }
            c.drawRoundRect(rect, r, r, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private final class Card extends FrameLayout {
        final ImageView cover = new ImageView(panel.getContext());
        final View lockScrim = new View(panel.getContext());
        final TextView badge = new TextView(panel.getContext());
        final TextView caption = new TextView(panel.getContext());
        final FrameOverlay frame = new FrameOverlay();
        volatile String id;

        Card() {
            super(panel.getContext());
            int radius = panel.dp(8);
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackgroundColor(0xff171d26);
            addView(cover, MATCH_PARENT, MATCH_PARENT);

            lockScrim.setBackgroundColor(0xa60c0f14);
            lockScrim.setVisibility(GONE);
            addView(lockScrim, MATCH_PARENT, MATCH_PARENT);

            badge.setTextSize(10);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(panel.dp(8), panel.dp(3), panel.dp(8), panel.dp(3));
            badge.setVisibility(GONE);
            LayoutParams badgeLp = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP | Gravity.END);
            badgeLp.setMargins(panel.dp(6), panel.dp(6), panel.dp(6), panel.dp(6));
            addView(badge, badgeLp);

            caption.setGravity(Gravity.CENTER);
            caption.setTypeface(Typeface.DEFAULT_BOLD);
            caption.setTextSize(12);
            caption.setLetterSpacing(0.04f);
            caption.setSingleLine(true);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            caption.setBackgroundColor(0xcc12151a);
            caption.setPadding(panel.dp(8), panel.dp(6), panel.dp(8), panel.dp(6));
            addView(caption, new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM));

            setForeground(frame);
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int h = Math.max(panel.dp(72), Math.round(w * 9f / 16f));
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }

        void bind(Item item) {
            id = item.map;
            boolean active = !item.locked && item.map.equals(selectedMap);
            frame.selected = active;
            frame.locked = item.locked;
            frame.invalidateSelf();
            lockScrim.setVisibility(item.locked ? VISIBLE : GONE);
            caption.setTextColor(item.locked ? TacticalPanel.MUTED : active ? TacticalPanel.TEXT : 0xffe4e8ee);
            caption.setText(item.title);
            if (item.badge != null) {
                badge.setVisibility(VISIBLE);
                badge.setText(item.badge);
                badge.setTextColor(item.locked ? TacticalPanel.MUTED : item.won ? TacticalPanel.AMBER : TacticalPanel.TEXT);
                badge.setBackgroundColor(item.won ? 0xd92e1d0d : 0xcc12151a);
            } else {
                badge.setVisibility(GONE);
            }

            Bitmap ready = cache.get(item.map);
            cover.setImageBitmap(ready);
            ArenaCatalog.Shot shot = catalog.shots.get(item.map);
            if (ready != null || shot == null) return;
            String target = item.map;
            panel.worker.execute(() -> {
                if (!target.equals(id)) return;
                Bitmap bitmap = cache.get(target);
                if (bitmap == null) {
                    try {
                        bitmap = decode(shot);
                        if (bitmap == null) return;
                        cache.put(target, bitmap);
                    } catch (IOException | IllegalArgumentException | SecurityException invalid) {
                        return;
                    }
                }
                Bitmap result = bitmap;
                panel.post(() -> { if (target.equals(id)) cover.setImageBitmap(result); });
            });
        }
    }

    @Override public View getView(int position, View recycled, ViewGroup parent) {
        Card card = recycled == null ? new Card() : (Card) recycled;
        card.bind(getItem(position));
        return card;
    }

    private static Bitmap decode(ArenaCatalog.Shot shot) throws IOException {
        try (ZipFile archive = new ZipFile(shot.pack)) {
            ZipEntry entry = archive.getEntry(shot.entry);
            if (entry == null || entry.getSize() > 32 * 1024 * 1024) return null;
            try (InputStream stream = new BufferedInputStream(archive.getInputStream(entry))) {
                if (shot.entry.toLowerCase(Locale.ROOT).endsWith(".tga")) {
                    Tga tga = new Tga(stream);
                    return Bitmap.createBitmap(tga.pixels, tga.width, tga.height, Bitmap.Config.RGB_565);
                }
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(stream, null, options);
                int side = Math.max(options.outWidth, options.outHeight);
                if (side <= 0 || side > 8192) return null;
                options.inJustDecodeBounds = false;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                options.inSampleSize = 1;
                while (side / options.inSampleSize > 512) options.inSampleSize *= 2;
                try (InputStream jpg = archive.getInputStream(entry)) {
                    return BitmapFactory.decodeStream(jpg, null, options);
                }
            }
        }
    }
}
