package com.example.firststep.map;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Bundled OpenStreetMap geometry. Coverage and screen coordinates use the tile map's projection. */
public final class CampusBasemap {
    private static final int BASE_ZOOM = 17;
    private static final int LAND = 1, GREEN = 2, SPORT = 3, WATER = 4, STREAM = 5;
    private static final int BUILDING = 8, PATH = 9, ROAD = 10, MAIN_ROAD = 11;
    private static final String ASSET = "map/miryong.bin.gz";

    private static final class Feature {
        final int layer;
        final Path shape = new Path();
        final RectF bounds = new RectF();
        final String name;
        float labelX, labelY;

        Feature(int layer, String name) {
            this.layer = layer;
            this.name = name;
        }
    }

    private static final class Data {
        double west, north, east, south;
        final List<Feature> features = new ArrayList<>();
        final List<Feature> names = new ArrayList<>();
    }

    private static Data cached;
    private final Data data;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF view = new RectF();
    private final RectF label = new RectF();
    private final ArrayList<RectF> labelSlots = new ArrayList<>();

    public CampusBasemap(Context context) {
        synchronized (CampusBasemap.class) {
            if (cached == null) {
                try {
                    cached = load(context);
                } catch (IOException e) {
                    Log.w("CampusBasemap", "Campus geometry is unavailable", e);
                    cached = new Data();
                }
            }
            data = cached;
        }
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        text.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
    }

    private static Data load(Context context) throws IOException {
        Data map = new Data();
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(context.getAssets().open(ASSET))))) {
            if (input.readInt() != 0x4d525931) throw new IOException("Unrecognized map format");
            map.west = Mercator.x(input.readDouble(), BASE_ZOOM);
            map.south = Mercator.y(input.readDouble(), BASE_ZOOM);
            map.east = Mercator.x(input.readDouble(), BASE_ZOOM);
            map.north = Mercator.y(input.readDouble(), BASE_ZOOM);
            int count = input.readInt();
            for (int i = 0; i < count; i++) {
                int layer = input.readUnsignedByte();
                byte[] utf8 = new byte[input.readUnsignedShort()];
                input.readFully(utf8);
                Feature f = new Feature(layer, new String(utf8, StandardCharsets.UTF_8));
                f.shape.setFillType(Path.FillType.EVEN_ODD);
                int rings = input.readUnsignedShort();
                for (int ring = 0; ring < rings; ring++) {
                    int points = input.readInt();
                    for (int j = 0; j < points; j++) {
                        float x = (float) (Mercator.x(input.readInt() / 1e7, BASE_ZOOM) - map.west);
                        float y = (float) (Mercator.y(input.readInt() / 1e7, BASE_ZOOM) - map.north);
                        if (j == 0) f.shape.moveTo(x, y);
                        else f.shape.lineTo(x, y);
                        if (j == points / 2 && ring == 0) {
                            f.labelX = x;
                            f.labelY = y;
                        }
                    }
                    if (isArea(layer)) f.shape.close();
                }
                f.shape.computeBounds(f.bounds, true);
                if (isArea(layer)) {
                    f.labelX = f.bounds.centerX();
                    f.labelY = f.bounds.centerY();
                }
                // Horizontal or vertical paths must still intersect a visible area.
                f.bounds.inset(-1f, -1f);
                map.features.add(f);
                if (!f.name.isEmpty()) map.names.add(f);
            }
        }
        return map;
    }

    private static boolean isArea(int layer) {
        return layer <= WATER || layer == BUILDING;
    }

    /** Returns false without drawing when any edge lies outside the bundled survey extract. */
    public boolean drawIfCovered(Canvas canvas, double left, double top, int zoom,
                                float scale, int width, int height) {
        if (data.features.isEmpty() || width <= 0 || height <= 0 || scale <= 0f) return false;
        double ratio = Math.scalb(1.0, zoom - BASE_ZOOM);
        double right = left + width / (double) scale, bottom = top + height / (double) scale;
        if (left < data.west * ratio || right > data.east * ratio
                || top < data.north * ratio || bottom > data.south * ratio) return false;
        float pixels = (float) (ratio * scale);
        float x = (float) (left / ratio - data.west), y = (float) (top / ratio - data.north);
        view.set(x, y, x + width / pixels, y + height / pixels);
        canvas.drawColor(0xfff5f2ea);
        canvas.save();
        canvas.scale(pixels, pixels);
        canvas.translate(-x, -y);
        float stroke = (float) (1.0 / Math.sqrt(ratio));
        for (Feature f : data.features) {
            if (!RectF.intersects(view, f.bounds)) continue;
            switch (f.layer) {
                case LAND: fill(canvas, f, 0xffefeee5); break;
                case GREEN: fill(canvas, f, 0xffcfdfba); break;
                case SPORT: fill(canvas, f, 0xffb8d8be); break;
                case WATER: fill(canvas, f, 0xffa8d1df); break;
                case STREAM: line(canvas, f, 0xffa8d1df, 2f * stroke); break;
                case BUILDING:
                    fill(canvas, f, 0xffd7cfc7);
                    if (zoom >= 16) line(canvas, f, 0xffb1a59d, 0.8f * stroke);
                    break;
                case PATH: line(canvas, f, 0xffd0b790, 1.4f * stroke); break;
                case ROAD:
                case MAIN_ROAD:
                    float lane = (f.layer == ROAD ? 3.8f : 7f) * stroke;
                    line(canvas, f, 0xffc5baaa, lane + 1.4f * stroke);
                    line(canvas, f, f.layer == ROAD ? 0xfffdfcf7 : 0xffffe8ae, lane);
                    break;
                default: break;
            }
        }
        canvas.restore();
        drawNames(canvas, x, y, pixels, scale, zoom, width, height);
        return true;
    }

    private void fill(Canvas canvas, Feature f, int color) {
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(f.shape, paint);
    }

    private void line(Canvas canvas, Feature f, int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        canvas.drawPath(f.shape, paint);
    }

    private void drawNames(Canvas canvas, float x, float y, float pixels, float scale,
                           int zoom, int width, int height) {
        int shown = 0;
        text.setTextSize(11f * scale);
        for (Feature f : data.names) {
            if (zoom < 16 && f.layer != MAIN_ROAD && f.layer != WATER) continue;
            if (!view.contains(f.labelX, f.labelY)) continue;
            float center = (f.labelX - x) * pixels;
            float baseline = (f.labelY - y) * pixels + 13f * scale;
            float half = text.measureText(f.name) / 2;
            label.set(center - half - scale * 3, baseline - 12 * scale,
                    center + half + scale * 3, baseline + 4 * scale);
            if (label.left < 0 || label.top < 0 || label.right > width || label.bottom > height) continue;
            boolean occupied = false;
            for (int i = 0; i < shown; i++) {
                if (RectF.intersects(labelSlots.get(i), label)) { occupied = true; break; }
            }
            if (occupied) continue;
            if (shown == labelSlots.size()) labelSlots.add(new RectF());
            labelSlots.get(shown++).set(label);
            text.setColor(0xfffaf9f3);
            text.setStyle(Paint.Style.STROKE);
            text.setStrokeWidth(2.2f * scale);
            canvas.drawText(f.name, center, baseline, text);
            text.setStyle(Paint.Style.FILL);
            text.setColor(0xff484c48);
            canvas.drawText(f.name, center, baseline, text);
        }
    }
}
