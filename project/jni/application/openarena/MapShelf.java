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
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static android.view.ViewGroup.LayoutParams.*;

/** Horizontal-scrolling 3-row compact map carousel shared by Normal, Creative, Tier, and Host screens. */
final class MapShelf {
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
    private final List<Card> cards = new ArrayList<>();
    private final HorizontalScrollView scroller;
    private final GridPlane plane;
    private final TextView emptyView;
    private Consumer<Item> onPick;
    private String selectedMap;
    private final LruCache<String, Bitmap> cache;

    MapShelf(TacticalPanel panel, ArenaCatalog catalog, LruCache<String, Bitmap> cache) {
        this.panel = panel;
        this.catalog = catalog;
        this.cache = cache;
        this.scroller = new HorizontalScrollView(panel.getContext()) {
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int w = MeasureSpec.getSize(widthMeasureSpec);
                int h = MeasureSpec.getSize(heightMeasureSpec);
                plane.updateViewport(w, h);
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroller.setFillViewport(true);
        this.plane = new GridPlane();
        scroller.addView(plane, new FrameLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT));

        emptyView = new TextView(panel.getContext());
        emptyView.setText(panel.text(R.string.arb_no_maps));
        emptyView.setTextColor(TacticalPanel.MUTED);
        emptyView.setTextSize(13);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setVisibility(View.GONE);
    }

    View createView(Consumer<Item> listener) {
        this.onPick = listener;
        FrameLayout box = new FrameLayout(panel.getContext());
        box.addView(scroller, MATCH_PARENT, MATCH_PARENT);
        box.addView(emptyView, MATCH_PARENT, MATCH_PARENT);
        rebuild();
        return box;
    }

    void select(String map) {
        selectedMap = map;
        for (Card card : cards) card.updateSelection();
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
        rebuild();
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
        rebuild();
        return active;
    }

    private void rebuild() {
        plane.removeAllViews();
        cards.clear();
        emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        scroller.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        for (Item item : items) {
            Card card = new Card();
            card.bind(item);
            card.setOnClickListener(v -> {
                if (onPick != null) onPick.accept(item);
            });
            cards.add(card);
            plane.addView(card);
        }
        plane.requestLayout();
        scrollToSelected();
    }

    private void scrollToSelected() {
        if (selectedMap == null) return;
        int selectedIndex = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).map.equals(selectedMap)) { selectedIndex = i; break; }
        }
        if (selectedIndex < 0) return;
        final int col = selectedIndex / ArenaCatalog.ROWS;
        scroller.post(() -> {
            ArenaCatalog.GridMetrics m = plane.metrics;
            if (m == null || col < m.visibleCols) return;
            int targetX = Math.max(0, m.hPad + col * (m.cardW + m.hGap) - m.hPad);
            scroller.scrollTo(targetX, 0);
        });
    }

    /** Lays out cards column-major across exactly 3 horizontal rows, guaranteed never to clip vertically. */
    private final class GridPlane extends ViewGroup {
        private int viewportW, viewportH;
        ArenaCatalog.GridMetrics metrics;

        GridPlane() {
            super(panel.getContext());
        }

        void updateViewport(int w, int h) {
            if (w <= 0 || h <= 0) return;
            viewportW = w;
            viewportH = h;
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int availH = viewportH > 0 ? viewportH : MeasureSpec.getSize(heightMeasureSpec);
            int availW = viewportW > 0 ? viewportW : MeasureSpec.getSize(widthMeasureSpec);
            if (availH <= 0) availH = panel.dp(210);
            if (availW <= 0) availW = panel.dp(600);

            int hPad = panel.dp(12);
            int vPad = panel.dp(4);
            int hGap = panel.dp(7);
            int vGap = panel.dp(6);
            metrics = ArenaCatalog.GridMetrics.compute(availW, availH, hPad, vPad, hGap, vGap, getChildCount());

            int cwSpec = MeasureSpec.makeMeasureSpec(metrics.cardW, MeasureSpec.EXACTLY);
            int chSpec = MeasureSpec.makeMeasureSpec(metrics.cardH, MeasureSpec.EXACTLY);
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(cwSpec, chSpec);
            }
            setMeasuredDimension(metrics.totalW, availH);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            if (metrics == null) return;
            int count = getChildCount();
            int availH = b - t;
            int gridH = metrics.rows * metrics.cardH + (metrics.rows - 1) * metrics.vGap;
            int startY = Math.max(metrics.vPad, (availH - gridH) / 2);
            for (int i = 0; i < count; i++) {
                int col = i / metrics.rows;
                int row = i % metrics.rows;
                int x = metrics.hPad + col * (metrics.cardW + metrics.hGap);
                int y = startY + row * (metrics.cardH + metrics.vGap);
                getChildAt(i).layout(x, y, x + metrics.cardW, y + metrics.cardH);
            }
        }
    }

    private final class FrameOverlay extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        boolean selected, locked;

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float stroke = selected ? panel.dp(2) : panel.dp(1);
            float half = stroke * 0.5f;
            float r = panel.dp(6);
            rect.set(b.left + half, b.top + half, b.right - half, b.bottom - half);
            paint.setStyle(Paint.Style.STROKE);
            if (selected) {
                paint.setColor(0x55e88a2e);
                paint.setStrokeWidth(panel.dp(4));
                c.drawRoundRect(rect, r, r, paint);
                paint.setColor(TacticalPanel.AMBER);
                paint.setStrokeWidth(stroke);
            } else {
                paint.setColor(locked ? 0x33c8cfd8 : 0x66c8cfd8);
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
        Item bound;

        Card() {
            super(panel.getContext());
            int radius = panel.dp(6);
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

            badge.setTextSize(9);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(panel.dp(5), panel.dp(2), panel.dp(5), panel.dp(2));
            badge.setVisibility(GONE);
            LayoutParams badgeLp = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP | Gravity.END);
            badgeLp.setMargins(panel.dp(4), panel.dp(4), panel.dp(4), panel.dp(4));
            addView(badge, badgeLp);

            caption.setGravity(Gravity.CENTER);
            caption.setTypeface(Typeface.DEFAULT_BOLD);
            caption.setTextSize(10.5f);
            caption.setLetterSpacing(0.03f);
            caption.setSingleLine(true);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            caption.setBackgroundColor(0xc812151a);
            caption.setPadding(panel.dp(5), panel.dp(3), panel.dp(5), panel.dp(3));
            addView(caption, new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM));

            setForeground(frame);
        }

        void updateSelection() {
            if (bound == null) return;
            boolean active = !bound.locked && bound.map.equals(selectedMap);
            frame.selected = active;
            frame.locked = bound.locked;
            frame.invalidateSelf();
            caption.setTextColor(bound.locked ? TacticalPanel.MUTED
                    : active ? TacticalPanel.AMBER : TacticalPanel.TEXT);
        }

        void bind(Item item) {
            bound = item;
            id = item.map;
            lockScrim.setVisibility(item.locked ? VISIBLE : GONE);
            caption.setText(item.title);
            updateSelection();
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
                while (side / options.inSampleSize > 320) options.inSampleSize *= 2;
                try (InputStream jpg = archive.getInputStream(entry)) {
                    return BitmapFactory.decodeStream(jpg, null, options);
                }
            }
        }
    }
}
