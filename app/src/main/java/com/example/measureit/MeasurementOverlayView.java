package com.example.measureit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.List;

public class MeasurementOverlayView extends View {
    private final List<PointF> bitmapPoints = new ArrayList<>();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ImageView imageView;
    private OnPointAddedListener listener;
    private int maximumPoints;

    public interface OnPointAddedListener { void onPointAdded(int count); }

    public MeasurementOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClickable(true);
        linePaint.setColor(Color.rgb(69, 73, 229));
        linePaint.setStrokeWidth(6f);
        pointPaint.setColor(Color.rgb(225, 62, 120));
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextSize(30f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setImageView(ImageView view) { imageView = view; }
    public void setOnPointAddedListener(OnPointAddedListener value) { listener = value; }

    /** Enables point collection for an active calibration or measurement step. */
    public void setMaximumPoints(int value) {
        maximumPoints = Math.max(0, value);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP) return true;
        performClick();
        if (maximumPoints == 0 || imageView == null || imageView.getDrawable() == null
                || bitmapPoints.size() >= maximumPoints) {
            return true;
        }
        PointF bitmapPoint = viewToBitmap(event.getX(), event.getY());
        if (bitmapPoint == null) return true;
        bitmapPoints.add(bitmapPoint);
        invalidate();
        if (listener != null) listener.onPointAdded(bitmapPoints.size());
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private PointF viewToBitmap(float x, float y) {
        Drawable drawable = imageView.getDrawable();
        Matrix inverse = new Matrix();
        if (!imageView.getImageMatrix().invert(inverse)) return null;
        float[] values = {x, y};
        inverse.mapPoints(values);
        if (values[0] < 0 || values[1] < 0
                || values[0] > drawable.getIntrinsicWidth()
                || values[1] > drawable.getIntrinsicHeight()) {
            return null;
        }
        return new PointF(values[0], values[1]);
    }

    private PointF bitmapToView(PointF point) {
        float[] values = {point.x, point.y};
        imageView.getImageMatrix().mapPoints(values);
        return new PointF(values[0], values[1]);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (int i = 0; i < bitmapPoints.size(); i++) {
            PointF point = bitmapToView(bitmapPoints.get(i));
            if (i % 2 == 1) {
                PointF previous = bitmapToView(bitmapPoints.get(i - 1));
                canvas.drawLine(previous.x, previous.y, point.x, point.y, linePaint);
            }
            canvas.drawCircle(point.x, point.y, 15f, pointPaint);
            canvas.drawText(String.valueOf(i + 1), point.x, point.y + 10f, labelPaint);
        }
    }

    public float distanceBetween(int first, int second) {
        PointF a = bitmapPoints.get(first);
        PointF b = bitmapPoints.get(second);
        return (float) Math.hypot(a.x - b.x, a.y - b.y);
    }

    public boolean removeLastPoint() {
        if (bitmapPoints.isEmpty()) return false;
        bitmapPoints.remove(bitmapPoints.size() - 1);
        invalidate();
        return true;
    }

    public void clearPoints() {
        bitmapPoints.clear();
        invalidate();
    }
}
