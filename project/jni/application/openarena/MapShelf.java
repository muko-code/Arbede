package com.mukocode.arbede;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static android.view.ViewGroup.LayoutParams.*;

final class MapShelf extends BaseAdapter {
    private final TacticalPanel panel;
    private final ArenaCatalog catalog;
    private final Room room;
    private List<String> maps;
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String id, Bitmap bitmap) { return bitmap.getByteCount(); }
    };

    MapShelf(TacticalPanel panel, ArenaCatalog catalog, Room room) {
        this.panel = panel;
        this.catalog = catalog;
        this.room = room;
        filter(-1);
    }

    void filter(int mode) {
        maps = catalog.shelf(mode);
        if (!maps.contains(room.map)) room.map = maps.isEmpty() ? null : maps.get(0);
        notifyDataSetChanged();
    }

    @Override public int getCount() { return maps.size(); }
    @Override public String getItem(int position) { return maps.get(position); }
    @Override public long getItemId(int position) { return position; }

    private final class Card extends FrameLayout {
        final ImageView cover = new ImageView(panel.getContext());
        final TextView caption = new TextView(panel.getContext());
        volatile String id;

        Card() {
            super(panel.getContext());
            setBackground(panel.new Bevel());
            int pad = panel.dp(4);
            setPadding(pad, pad, pad, pad);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackgroundColor(0xff171d26);
            addView(cover, MATCH_PARENT, panel.dp(94));
            caption.setGravity(Gravity.CENTER);
            caption.setTypeface(Typeface.DEFAULT_BOLD);
            caption.setTextSize(12);
            caption.setBackgroundColor(0xd914171c);
            caption.setPadding(pad, pad, pad, pad);
            addView(caption, new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM));
        }

        @Override public void setSelected(boolean selected) {
            super.setSelected(id != null && id.equals(room.map));
        }

        void bind(String map) {
            id = map;
            setSelected(map.equals(room.map));
            caption.setTextColor(isSelected() ? TacticalPanel.AMBER : TacticalPanel.TEXT);
            caption.setText(map);
            Bitmap ready = cache.get(map);
            cover.setImageBitmap(ready);
            ArenaCatalog.Shot shot = catalog.shots.get(map);
            if (ready != null || shot == null) return;
            panel.worker.execute(() -> {
                if (!map.equals(id)) return;
                Bitmap bitmap = cache.get(map);
                if (bitmap == null) {
                    try {
                        bitmap = decode(shot);
                        if (bitmap == null) return;
                        cache.put(map, bitmap);
                    } catch (IOException | IllegalArgumentException | SecurityException invalid) {
                        return;
                    }
                }
                Bitmap result = bitmap;
                panel.post(() -> { if (map.equals(id)) cover.setImageBitmap(result); });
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
                while (side / options.inSampleSize > 384) options.inSampleSize *= 2;
                try (InputStream jpg = archive.getInputStream(entry)) {
                    return BitmapFactory.decodeStream(jpg, null, options);
                }
            }
        }
    }
}
