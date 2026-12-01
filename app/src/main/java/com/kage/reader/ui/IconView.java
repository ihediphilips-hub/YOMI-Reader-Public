package com.kage.reader.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Simple line icons drawn on a 24x24 grid, so the app needs no icon assets. */
public class IconView extends View {
    public enum Kind {
        SEARCH, BACK, HISTORY, HEART, COMPASS, FEED, DOWNLOAD, BOOKMARK, DICE,
        STORAGE, CLOSE, SETTINGS, SORT, PREV, NEXT, LIST,
        LIBRARY, UPDATES, MORE, TRASH, REFRESH, INFO, GHOST, CHECK, PLAY, PLUS, GLOBE,
        SHARE, GRID, STAR, STAR_FILLED, CHEVRON_DOWN, CHEVRON_UP, EDIT
    }

    private Kind kind;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public IconView(Context context, Kind kind, int color) {
        super(context);
        this.kind = kind;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.9f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        setColor(color);
        setContentDescription(kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '));
    }

    public void setColor(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        invalidate();
    }

    public void setKind(Kind kind) {
        this.kind = kind;
        setContentDescription(kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float contentWidth = getWidth() - getPaddingLeft() - getPaddingRight();
        float contentHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        float size = Math.min(contentWidth, contentHeight);
        if (size <= 0) return;
        c.save();
        c.translate(getPaddingLeft() + (contentWidth - size) / 2f,
                getPaddingTop() + (contentHeight - size) / 2f);
        c.scale(size / 24f, size / 24f);
        path.reset();
        switch (kind) {
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6.5f, stroke);
                c.drawLine(15.3f, 15.3f, 20.5f, 20.5f, stroke);
                break;
            case BACK:
                c.drawLine(20, 12, 5, 12, stroke);
                path.moveTo(11.5f, 5.5f);
                path.lineTo(5, 12);
                path.lineTo(11.5f, 18.5f);
                c.drawPath(path, stroke);
                break;
            case HISTORY:
                c.drawCircle(12, 12, 8.5f, stroke);
                c.drawLine(12, 7, 12, 12, stroke);
                c.drawLine(12, 12, 15.5f, 14, stroke);
                break;
            case HEART:
                path.moveTo(12, 20.2f);
                path.cubicTo(5, 15, 2.6f, 11.6f, 3.6f, 8.2f);
                path.cubicTo(4.5f, 5, 9.2f, 4.4f, 12, 8.4f);
                path.cubicTo(14.8f, 4.4f, 19.5f, 5, 20.4f, 8.2f);
                path.cubicTo(21.4f, 11.6f, 19, 15, 12, 20.2f);
                path.close();
                c.drawPath(path, stroke);
                break;
            case COMPASS:
                c.drawCircle(12, 12, 9, stroke);
                path.moveTo(15.8f, 8.2f);
                path.lineTo(13.3f, 13.3f);
                path.lineTo(8.2f, 15.8f);
                path.lineTo(10.7f, 10.7f);
                path.close();
                c.drawPath(path, stroke);
                break;
            case FEED:
                c.drawCircle(6, 18, 1.6f, fill);
                rect.set(-0.5f, 11.5f, 12.5f, 24.5f);
                c.drawArc(rect, 270, 90, false, stroke);
                rect.set(-6, 6, 18, 30);
                c.drawArc(rect, 270, 90, false, stroke);
                break;
            case DOWNLOAD:
                c.drawLine(12, 4, 12, 15, stroke);
                path.moveTo(7, 10.5f);
                path.lineTo(12, 15.5f);
                path.lineTo(17, 10.5f);
                c.drawPath(path, stroke);
                c.drawLine(5, 20, 19, 20, stroke);
                break;
            case BOOKMARK:
                path.moveTo(7, 4);
                path.lineTo(17, 4);
                path.lineTo(17, 20);
                path.lineTo(12, 16);
                path.lineTo(7, 20);
                path.close();
                c.drawPath(path, stroke);
                break;
            case DICE:
                rect.set(4, 4, 20, 20);
                c.drawRoundRect(rect, 3.5f, 3.5f, stroke);
                c.drawCircle(9, 9, 1.2f, fill);
                c.drawCircle(15, 9, 1.2f, fill);
                c.drawCircle(12, 12, 1.2f, fill);
                c.drawCircle(9, 15, 1.2f, fill);
                c.drawCircle(15, 15, 1.2f, fill);
                break;
            case STORAGE:
                rect.set(5, 3, 19, 21);
                c.drawRoundRect(rect, 2.5f, 2.5f, stroke);
                c.drawLine(9, 3.5f, 9, 8, stroke);
                c.drawLine(12, 3.5f, 12, 8, stroke);
                c.drawLine(15, 3.5f, 15, 8, stroke);
                break;
            case CLOSE:
                c.drawLine(6, 6, 18, 18, stroke);
                c.drawLine(18, 6, 6, 18, stroke);
                break;
            case SETTINGS:
                c.drawLine(4, 7, 20, 7, stroke);
                c.drawLine(4, 12, 20, 12, stroke);
                c.drawLine(4, 17, 20, 17, stroke);
                c.drawCircle(9, 7, 2, fill);
                c.drawCircle(15, 12, 2, fill);
                c.drawCircle(9, 17, 2, fill);
                break;
            case SORT:
                c.drawLine(4, 7, 20, 7, stroke);
                c.drawLine(7, 12, 17, 12, stroke);
                c.drawLine(10, 17, 14, 17, stroke);
                break;
            case PREV:
                c.drawLine(7, 5, 7, 19, stroke);
                path.moveTo(17, 6);
                path.lineTo(10, 12);
                path.lineTo(17, 18);
                c.drawPath(path, stroke);
                break;
            case NEXT:
                c.drawLine(17, 5, 17, 19, stroke);
                path.moveTo(7, 6);
                path.lineTo(14, 12);
                path.lineTo(7, 18);
                c.drawPath(path, stroke);
                break;
            case LIST:
                c.drawLine(9, 7, 20, 7, stroke);
                c.drawLine(9, 12, 20, 12, stroke);
                c.drawLine(9, 17, 20, 17, stroke);
                c.drawCircle(5, 7, 1.2f, fill);
                c.drawCircle(5, 12, 1.2f, fill);
                c.drawCircle(5, 17, 1.2f, fill);
                break;
            case LIBRARY:
                rect.set(4.5f, 4, 9, 20);
                c.drawRoundRect(rect, 1, 1, stroke);
                rect.set(10.5f, 4, 15, 20);
                c.drawRoundRect(rect, 1, 1, stroke);
                path.moveTo(16.6f, 5.4f);
                path.lineTo(20.4f, 4.4f);
                path.lineTo(23f, 18.8f);
                path.lineTo(19.2f, 19.8f);
                path.close();
                c.drawPath(path, stroke);
                break;
            case UPDATES:
                c.drawCircle(12, 12, 8.5f, stroke);
                c.drawLine(12, 7.5f, 12, 12.5f, stroke);
                c.drawCircle(12, 16.2f, 1.1f, fill);
                break;
            case MORE:
                c.drawCircle(12, 5.5f, 1.8f, fill);
                c.drawCircle(12, 12, 1.8f, fill);
                c.drawCircle(12, 18.5f, 1.8f, fill);
                break;
            case TRASH:
                c.drawLine(5, 7, 19, 7, stroke);
                path.moveTo(9.5f, 7);
                path.lineTo(9.5f, 4);
                path.lineTo(14.5f, 4);
                path.lineTo(14.5f, 7);
                c.drawPath(path, stroke);
                path.reset();
                path.moveTo(7, 7);
                path.lineTo(8, 20);
                path.lineTo(16, 20);
                path.lineTo(17, 7);
                c.drawPath(path, stroke);
                c.drawLine(10.5f, 11, 10.5f, 16, stroke);
                c.drawLine(13.5f, 11, 13.5f, 16, stroke);
                break;
            case REFRESH:
                rect.set(5, 5, 19, 19);
                c.drawArc(rect, -20, 300, false, stroke);
                path.moveTo(12, 1.5f);
                path.lineTo(15.5f, 5);
                path.lineTo(12, 8.5f);
                c.drawPath(path, stroke);
                break;
            case GLOBE:
                c.drawCircle(12, 12, 9, stroke);
                rect.set(8.2f, 3, 15.8f, 21);
                c.drawOval(rect, stroke);
                c.drawLine(3, 12, 21, 12, stroke);
                break;
            case INFO:
                c.drawCircle(12, 12, 9, stroke);
                c.drawLine(12, 11, 12, 16, stroke);
                c.drawCircle(12, 7.8f, 1.1f, fill);
                break;
            case GHOST:
                path.moveTo(6, 20);
                path.lineTo(6, 11);
                path.cubicTo(6, 4.5f, 18, 4.5f, 18, 11);
                path.lineTo(18, 20);
                path.lineTo(15.5f, 18);
                path.lineTo(13.7f, 20);
                path.lineTo(12, 18);
                path.lineTo(10.3f, 20);
                path.lineTo(8.5f, 18);
                path.close();
                c.drawPath(path, stroke);
                break;
            case PLUS:
                c.drawLine(12, 5, 12, 19, stroke);
                c.drawLine(5, 12, 19, 12, stroke);
                break;
            case PLAY:
                path.moveTo(8, 5.2f);
                path.lineTo(19.2f, 12);
                path.lineTo(8, 18.8f);
                path.close();
                c.drawPath(path, fill);
                c.drawPath(path, stroke);
                break;
            case CHECK:
                path.moveTo(5, 12.5f);
                path.lineTo(9.5f, 17);
                path.lineTo(19, 7.5f);
                c.drawPath(path, stroke);
                break;
            case SHARE:
                c.drawCircle(18, 5.5f, 2.4f, stroke);
                c.drawCircle(6, 12, 2.4f, stroke);
                c.drawCircle(18, 18.5f, 2.4f, stroke);
                c.drawLine(8.1f, 10.8f, 15.9f, 6.7f, stroke);
                c.drawLine(8.1f, 13.2f, 15.9f, 17.3f, stroke);
                break;
            case GRID:
                rect.set(4, 4, 10.5f, 10.5f);
                c.drawRoundRect(rect, 1.5f, 1.5f, stroke);
                rect.set(13.5f, 4, 20, 10.5f);
                c.drawRoundRect(rect, 1.5f, 1.5f, stroke);
                rect.set(4, 13.5f, 10.5f, 20);
                c.drawRoundRect(rect, 1.5f, 1.5f, stroke);
                rect.set(13.5f, 13.5f, 20, 20);
                c.drawRoundRect(rect, 1.5f, 1.5f, stroke);
                break;
            case STAR:
            case STAR_FILLED:
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float r = (i % 2 == 0) ? 9f : 4.1f;
                    float x = (float) (12 + r * Math.cos(a));
                    float y = (float) (12.6f + r * Math.sin(a));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                if (kind == Kind.STAR_FILLED) c.drawPath(path, fill);
                c.drawPath(path, stroke);
                break;
            case CHEVRON_DOWN:
                path.moveTo(6, 9);
                path.lineTo(12, 15);
                path.lineTo(18, 9);
                c.drawPath(path, stroke);
                break;
            case CHEVRON_UP:
                path.moveTo(6, 15);
                path.lineTo(12, 9);
                path.lineTo(18, 15);
                c.drawPath(path, stroke);
                break;
            case EDIT:
                path.moveTo(4.5f, 19.5f);
                path.lineTo(4.5f, 16);
                path.lineTo(16, 4.5f);
                path.lineTo(19.5f, 8);
                path.lineTo(8, 19.5f);
                path.close();
                c.drawPath(path, stroke);
                c.drawLine(13.3f, 7.2f, 16.8f, 10.7f, stroke);
                break;
            default:
                break;
        }
        c.restore();
    }
}
