package com.example.measureit;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MeasurementCalculatorTest {
    @Test
    public void calibrationAndRectangleMeasurement_useCorrectScale() {
        float scale = MeasurementCalculator.pixelsPerUnit(200f, 10f);
        assertEquals(20f, scale, 0.0001f);

        float length = MeasurementCalculator.realDistance(510f, scale);
        float width = MeasurementCalculator.realDistance(246f, scale);
        assertEquals(25.5f, length, 0.0001f);
        assertEquals(12.3f, width, 0.0001f);
        assertEquals(313.65f, MeasurementCalculator.rectangularArea(length, width), 0.0001f);
    }

    @Test
    public void distancePixels_usesPythagoreanDistance() {
        assertEquals(5f, MeasurementCalculator.distancePixels(0f, 0f, 3f, 4f), 0.0001f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void calibration_rejectsZeroReferenceDistance() {
        MeasurementCalculator.pixelsPerUnit(100f, 0f);
    }
}
