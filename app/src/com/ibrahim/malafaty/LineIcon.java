package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Thin line icons drawn in code, so the app does not depend on emoji fonts. */
public class LineIcon extends View {

    public static final int FOLDER = 0, IMAGE = 1, VIDEO = 2, AUDIO = 3, DOC = 4, DOWNLOAD = 5,
            APPS = 6, TRASH = 7, GEAR = 8, BACK = 9, SHARE = 10, SORT = 11, PLUS = 12, EYE = 13,
            MOON = 14, SUN = 15, LOCK = 16, BELL = 17, INFO = 18, PALETTE = 19, FONT = 20,
            STORAGE = 21, GRID = 22, LIST = 23, CLOCK = 24, SLIDERS = 25, LAYERS = 26, SEARCH = 27, MENU = 28, GLOBE = 29, PLAY = 30, PAUSE = 31;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int kind;
    private int color = 0xFFFFFFFF;

    public LineIcon(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    public LineIcon kind(int k) { this.kind = k; invalidate(); return this; }

    public LineIcon color(int c) { this.color = c; invalidate(); return this; }

    public LineIcon stroke(float dp) { this.strokeDp = dp; invalidate(); return this; }

    private float strokeDp = 1.9f;

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float s = Math.min(w, h) / 24f;
        canvas.save();
        canvas.translate((w - 24 * s) / 2f, (h - 24 * s) / 2f);
        canvas.scale(s, s);
        p.setColor(color);
        p.setStrokeWidth(strokeDp);
        path.reset();
        paint(canvas);
        canvas.restore();
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2) {
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        c.drawPath(path, p);
    }

    private void rrect(Canvas c, float l, float t, float r, float b, float rad) {
        rect.set(l, t, r, b);
        path.reset();
        path.addRoundRect(rect, rad, rad, Path.Direction.CW);
        c.drawPath(path, p);
    }

    private void circle(Canvas c, float cx, float cy, float r) {
        path.reset();
        path.addCircle(cx, cy, r, Path.Direction.CW);
        c.drawPath(path, p);
    }

    private void paint(Canvas c) {
        switch (kind) {
            case FOLDER:
                path.reset();
                path.moveTo(3, 8);
                path.lineTo(3, 19);
                path.lineTo(21, 19);
                path.lineTo(21, 9);
                path.lineTo(11, 9);
                path.lineTo(9, 6);
                path.lineTo(3, 6);
                path.close();
                c.drawPath(path, p);
                break;
            case IMAGE:
                rrect(c, 3.5f, 4.5f, 20.5f, 19.5f, 3);
                circle(c, 8.8f, 9.4f, 1.7f);
                path.reset();
                path.moveTo(4.5f, 17.5f);
                path.lineTo(10, 12);
                path.lineTo(13.5f, 15.5f);
                path.lineTo(16.5f, 12.5f);
                path.lineTo(20, 16);
                c.drawPath(path, p);
                break;
            case VIDEO:
                rrect(c, 3.5f, 6.5f, 20.5f, 17.5f, 3);
                path.reset();
                path.moveTo(10.5f, 10);
                path.lineTo(15.5f, 12);
                path.lineTo(10.5f, 14);
                path.close();
                c.drawPath(path, p);
                break;
            case AUDIO:
                circle(c, 7.5f, 17, 2.4f);
                circle(c, 17, 15.5f, 2.4f);
                line(c, 9.9f, 17, 9.9f, 8);
                line(c, 19.4f, 15.5f, 19.4f, 6.5f);
                line(c, 9.9f, 8, 19.4f, 6.5f);
                break;
            case DOC:
                path.reset();
                path.moveTo(6, 3.5f);
                path.lineTo(14, 3.5f);
                path.lineTo(18.5f, 8);
                path.lineTo(18.5f, 20.5f);
                path.lineTo(6, 20.5f);
                path.close();
                c.drawPath(path, p);
                line(c, 14, 3.5f, 14, 8);
                line(c, 14, 8, 18.5f, 8);
                line(c, 9, 13, 15.5f, 13);
                line(c, 9, 16.5f, 15.5f, 16.5f);
                break;
            case DOWNLOAD:
                line(c, 12, 4, 12, 14.5f);
                path.reset();
                path.moveTo(8, 10.5f);
                path.lineTo(12, 14.5f);
                path.lineTo(16, 10.5f);
                c.drawPath(path, p);
                line(c, 5, 19.5f, 19, 19.5f);
                break;
            case APPS:
            case GRID:
                rrect(c, 4, 4, 10.5f, 10.5f, 2);
                rrect(c, 13.5f, 4, 20, 10.5f, 2);
                rrect(c, 4, 13.5f, 10.5f, 20, 2);
                rrect(c, 13.5f, 13.5f, 20, 20, 2);
                break;
            case LIST:
                for (int i = 0; i < 3; i++) {
                    float y = 6.5f + i * 5.5f;
                    circle(c, 5, y, 1.1f);
                    line(c, 9, y, 20, y);
                }
                break;
            case TRASH:
                line(c, 4.5f, 7, 19.5f, 7);
                line(c, 9.5f, 7, 9.5f, 4.5f);
                line(c, 14.5f, 7, 14.5f, 4.5f);
                line(c, 9.5f, 4.5f, 14.5f, 4.5f);
                path.reset();
                path.moveTo(6.5f, 7);
                path.lineTo(7.5f, 20.5f);
                path.lineTo(16.5f, 20.5f);
                path.lineTo(17.5f, 7);
                c.drawPath(path, p);
                line(c, 10.5f, 10.5f, 10.8f, 17.5f);
                line(c, 13.5f, 10.5f, 13.2f, 17.5f);
                break;
            case GEAR:
                circle(c, 12, 12, 3.4f);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    float x1 = (float) (12 + Math.cos(a) * 5.6), y1 = (float) (12 + Math.sin(a) * 5.6);
                    float x2 = (float) (12 + Math.cos(a) * 8.4), y2 = (float) (12 + Math.sin(a) * 8.4);
                    line(c, x1, y1, x2, y2);
                }
                break;
            case BACK:
                path.reset();
                path.moveTo(9, 5);
                path.lineTo(16, 12);
                path.lineTo(9, 19);
                c.drawPath(path, p);
                break;
            case SHARE:
                circle(c, 6, 12, 2.4f);
                circle(c, 17.5f, 6, 2.4f);
                circle(c, 17.5f, 18, 2.4f);
                line(c, 8.2f, 10.9f, 15.4f, 7.1f);
                line(c, 8.2f, 13.1f, 15.4f, 16.9f);
                break;
            case SORT:
                line(c, 8, 4.5f, 8, 19.5f);
                path.reset();
                path.moveTo(5, 7.5f);
                path.lineTo(8, 4.5f);
                path.lineTo(11, 7.5f);
                c.drawPath(path, p);
                line(c, 16, 19.5f, 16, 4.5f);
                path.reset();
                path.moveTo(13, 16.5f);
                path.lineTo(16, 19.5f);
                path.lineTo(19, 16.5f);
                c.drawPath(path, p);
                break;
            case PLUS:
                line(c, 12, 5, 12, 19);
                line(c, 5, 12, 19, 12);
                break;
            case EYE:
                path.reset();
                path.moveTo(2.5f, 12);
                path.cubicTo(5, 7, 8.5f, 5.5f, 12, 5.5f);
                path.cubicTo(15.5f, 5.5f, 19, 7, 21.5f, 12);
                path.cubicTo(19, 17, 15.5f, 18.5f, 12, 18.5f);
                path.cubicTo(8.5f, 18.5f, 5, 17, 2.5f, 12);
                path.close();
                c.drawPath(path, p);
                circle(c, 12, 12, 2.6f);
                break;
            case MOON:
                path.reset();
                path.moveTo(15.5f, 3.5f);
                path.cubicTo(10, 5, 7, 8.5f, 7, 12.5f);
                path.cubicTo(7, 16.5f, 10, 19.5f, 15.5f, 20.5f);
                path.cubicTo(10.5f, 21.5f, 4, 18, 4, 12.5f);
                path.cubicTo(4, 7.5f, 9.5f, 3.5f, 15.5f, 3.5f);
                path.close();
                c.drawPath(path, p);
                break;
            case SUN:
                circle(c, 12, 12, 4);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    float x1 = (float) (12 + Math.cos(a) * 6.2), y1 = (float) (12 + Math.sin(a) * 6.2);
                    float x2 = (float) (12 + Math.cos(a) * 8.6), y2 = (float) (12 + Math.sin(a) * 8.6);
                    line(c, x1, y1, x2, y2);
                }
                break;
            case LOCK:
                rrect(c, 5, 10.5f, 19, 20.5f, 2.5f);
                path.reset();
                path.moveTo(8, 10.5f);
                path.lineTo(8, 8);
                path.cubicTo(8, 5.5f, 10, 4, 12, 4);
                path.cubicTo(14, 4, 16, 5.5f, 16, 8);
                path.lineTo(16, 10.5f);
                c.drawPath(path, p);
                break;
            case BELL:
                path.reset();
                path.moveTo(6, 17);
                path.lineTo(6, 11);
                path.cubicTo(6, 7.7f, 8.7f, 5, 12, 5);
                path.cubicTo(15.3f, 5, 18, 7.7f, 18, 11);
                path.lineTo(18, 17);
                path.lineTo(20, 19);
                path.lineTo(4, 19);
                path.close();
                c.drawPath(path, p);
                line(c, 10, 21, 14, 21);
                break;
            case INFO:
                circle(c, 12, 12, 8.5f);
                circle(c, 12, 8.2f, 0.9f);
                line(c, 12, 11, 12, 16.5f);
                break;
            case PALETTE:
                path.reset();
                path.addCircle(12, 12, 8.5f, Path.Direction.CW);
                c.drawPath(path, p);
                circle(c, 9, 9.5f, 1.2f);
                circle(c, 15, 9.5f, 1.2f);
                circle(c, 8.5f, 15, 1.2f);
                circle(c, 14.5f, 15.5f, 1.2f);
                break;
            case FONT:
                line(c, 5, 19, 11, 5);
                line(c, 11, 5, 17, 19);
                line(c, 7.5f, 14, 14.5f, 14);
                break;
            case STORAGE:
                rrect(c, 3, 5.5f, 21, 18.5f, 3);
                line(c, 3, 11, 21, 11);
                circle(c, 7, 14.7f, 1);
                break;
            case LAYERS:
                path.reset();
                path.moveTo(12, 3.5f);
                path.lineTo(20.5f, 8);
                path.lineTo(12, 12.5f);
                path.lineTo(3.5f, 8);
                path.close();
                c.drawPath(path, p);
                path.reset();
                path.moveTo(4, 12.5f);
                path.lineTo(12, 16.5f);
                path.lineTo(20, 12.5f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(4, 16.5f);
                path.lineTo(12, 20.5f);
                path.lineTo(20, 16.5f);
                c.drawPath(path, p);
                break;
            case GLOBE:
                circle(c, 12, 12, 8.5f);
                line(c, 3.5f, 12, 20.5f, 12);
                path.reset();
                path.moveTo(12, 3.5f);
                path.cubicTo(8.5f, 7, 8.5f, 17, 12, 20.5f);
                path.cubicTo(15.5f, 17, 15.5f, 7, 12, 3.5f);
                c.drawPath(path, p);
                break;
            case MENU:
                line(c, 4, 7, 20, 7);
                line(c, 4, 12, 20, 12);
                line(c, 4, 17, 20, 17);
                break;
            case PLAY:
                path.reset();
                path.moveTo(8, 5);
                path.lineTo(19, 12);
                path.lineTo(8, 19);
                path.close();
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case PAUSE:
                p.setStyle(Paint.Style.FILL);
                c.drawRect(7.5f, 5, 10.5f, 19, p);
                c.drawRect(13.5f, 5, 16.5f, 19, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case SEARCH:
                circle(c, 11, 11, 6.5f);
                line(c, 15.8f, 15.8f, 20.5f, 20.5f);
                break;
            case SLIDERS:
                line(c, 4, 7, 20, 7);
                circle(c, 9, 7, 2);
                line(c, 4, 12, 20, 12);
                circle(c, 15, 12, 2);
                line(c, 4, 17, 20, 17);
                circle(c, 8, 17, 2);
                break;
            case CLOCK:
                circle(c, 12, 12, 8.5f);
                line(c, 12, 7.5f, 12, 12);
                line(c, 12, 12, 15.5f, 14);
                break;
        }
    }
}
