package com.example.measureit;

/** Pure measurement math used by the calibrated manual measurement flow. */
public final class MeasurementCalculator {
    private MeasurementCalculator() {
    }

    public static float distancePixels(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }

    public static float pixelsPerUnit(float pixelDistance, float realDistance) {
        if (pixelDistance <= 0f || realDistance <= 0f) {
            throw new IllegalArgumentException("Distances must be greater than zero.");
        }
        return pixelDistance / realDistance;
    }

    public static float realDistance(float pixelDistance, float pixelsPerUnit) {
        if (pixelDistance < 0f || pixelsPerUnit <= 0f) {
            throw new IllegalArgumentException("Scale must be greater than zero.");
        }
        return pixelDistance / pixelsPerUnit;
    }

    public static float rectangularArea(float length, float width) {
        if (length < 0f || width < 0f) {
            throw new IllegalArgumentException("Dimensions cannot be negative.");
        }
        return length * width;
    }
}
