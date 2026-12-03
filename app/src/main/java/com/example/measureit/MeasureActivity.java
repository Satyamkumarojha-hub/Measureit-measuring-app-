package com.example.measureit;

import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.InputStream;
import java.text.DateFormat;
import java.util.Date;

public class MeasureActivity extends AppCompatActivity {
    private ImageView imagePreview;
    private MeasurementOverlayView overlay;
    private TextView txtResult;
    private Button btnCalibrate, btnCalculate;
    private ActivityResultLauncher<String> imagePicker;

    private Uri selectedUri;
    private float pixelsPerUnit;
    private String selectedUnit = "cm";
    private boolean calibrated;
    private Mode mode = Mode.NONE;

    private enum Mode { NONE, CALIBRATE, MEASURE }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_measure);

        imagePreview = findViewById(R.id.imagePreview);
        overlay = findViewById(R.id.measurementOverlay);
        txtResult = findViewById(R.id.txtResult);
        btnCalibrate = findViewById(R.id.btnCalibrate);
        btnCalculate = findViewById(R.id.btnCalculate);

        overlay.setImageView(imagePreview);
        overlay.setOnPointAddedListener(this::onPointAdded);
        imagePicker = registerForActivityResult(new ActivityResultContracts.GetContent(), this::loadSelectedImage);

        findViewById(R.id.btnUpload).setOnClickListener(v -> imagePicker.launch("image/*"));
        findViewById(R.id.btnDemo).setOnClickListener(v -> showDemoChooser());
        findViewById(R.id.btnUploadAnother).setOnClickListener(v -> imagePicker.launch("image/*"));
        btnCalibrate.setOnClickListener(v -> beginCalibration());
        btnCalculate.setOnClickListener(v -> beginMeasurement());
        findViewById(R.id.btnReset).setOnClickListener(v -> resetMeasurement());
        findViewById(R.id.btnUndo).setOnClickListener(v -> undoPoint());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveResult());
        findViewById(R.id.btnShare).setOnClickListener(v -> shareResult());

        if (savedInstanceState != null) {
            Uri restoredUri = savedInstanceState.getParcelable("uri");
            float restoredScale = savedInstanceState.getFloat("scale");
            String restoredUnit = savedInstanceState.getString("unit", "cm");
            boolean wasCalibrated = savedInstanceState.getBoolean("calibrated");
            if (restoredUri != null) {
                loadSelectedImage(restoredUri);
                selectedUri = restoredUri;
                pixelsPerUnit = restoredScale;
                selectedUnit = restoredUnit;
                calibrated = wasCalibrated;
                if (calibrated) {
                    txtResult.setText(getString(R.string.calibration_success, pixelsPerUnit, selectedUnit));
                }
            }
        }
    }

    private void loadSelectedImage(Uri uri) {
        if (uri == null) return;
        try {
            Bitmap bitmap = decodeScaledBitmap(uri, 2048);
            imagePreview.setImageBitmap(rotateForExif(bitmap, uri));
            selectedUri = uri;
            calibrated = false;
            pixelsPerUnit = 0f;
            mode = Mode.NONE;
            overlay.clearPoints();
            overlay.setMaximumPoints(0);
            txtResult.setText(R.string.image_ready);
            Toast.makeText(this, R.string.image_uploaded, Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            txtResult.setText(R.string.image_load_failed);
            Toast.makeText(this, R.string.image_load_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void showDemoChooser() {
        String[] demos = {getString(R.string.demo_rectangle), getString(R.string.demo_polygon)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.choose_demo)
                .setItems(demos, (dialog, which) -> loadDemoImage(
                        which == 0 ? R.drawable.demo_rectangle_reference : R.drawable.demo_irregular_shape))
                .show();
    }

    private void loadDemoImage(int drawableRes) {
        Bitmap bitmap = BitmapFactory.decodeResource(getResources(), drawableRes);
        if (bitmap == null) {
            Toast.makeText(this, R.string.image_load_failed, Toast.LENGTH_LONG).show();
            return;
        }
        imagePreview.setImageBitmap(bitmap);
        selectedUri = null;
        calibrated = false;
        pixelsPerUnit = 0f;
        mode = Mode.NONE;
        overlay.clearPoints();
        overlay.setMaximumPoints(0);
        txtResult.setText(R.string.demo_image_ready);
    }

    private Bitmap decodeScaledBitmap(Uri uri, int maxDimension) throws Exception {
        ContentResolver resolver = getContentResolver();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, bounds);
        }
        int sample = 1;
        while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDimension) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        try (InputStream stream = resolver.openInputStream(uri)) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
            if (bitmap == null) throw new IllegalArgumentException("Unsupported image");
            return bitmap;
        }
    }

    private Bitmap rotateForExif(Bitmap bitmap, Uri uri) {
        try (ParcelFileDescriptor descriptor = getContentResolver().openFileDescriptor(uri, "r")) {
            if (descriptor == null) return bitmap;
            int orientation = new ExifInterface(descriptor.getFileDescriptor())
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            if (orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) {
                matrix.setScale(-1, 1);
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) {
                matrix.setRotate(180);
            } else if (orientation == ExifInterface.ORIENTATION_FLIP_VERTICAL) {
                matrix.setScale(1, -1);
            } else if (orientation == ExifInterface.ORIENTATION_TRANSPOSE) {
                matrix.setRotate(90);
                matrix.postScale(-1, 1);
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_90) {
                matrix.setRotate(90);
            } else if (orientation == ExifInterface.ORIENTATION_TRANSVERSE) {
                matrix.setRotate(-90);
                matrix.postScale(-1, 1);
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) {
                matrix.setRotate(-90);
            } else {
                return bitmap;
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (Exception ignored) {
            return bitmap;
        }
    }

    private void beginCalibration() {
        if (!hasImage()) return;
        mode = Mode.CALIBRATE;
        overlay.clearPoints();
        overlay.setMaximumPoints(2);
        txtResult.setText(R.string.calibration_instruction);
    }

    private void beginMeasurement() {
        if (!hasImage()) return;
        if (!calibrated) {
            Toast.makeText(this, R.string.calibrate_first, Toast.LENGTH_LONG).show();
            return;
        }
        mode = Mode.MEASURE;
        overlay.clearPoints();
        overlay.setMaximumPoints(4);
        txtResult.setText(R.string.measurement_instruction);
    }

    private boolean hasImage() {
        if (imagePreview.getDrawable() != null) return true;
        Toast.makeText(this, R.string.upload_first, Toast.LENGTH_SHORT).show();
        return false;
    }

    private void onPointAdded(int count) {
        if (mode == Mode.CALIBRATE && count == 2) showCalibrationDialog();
        if (mode == Mode.MEASURE) {
            int message = count == 1 ? R.string.select_length_end : count == 2 ? R.string.select_width_start :
                    count == 3 ? R.string.select_width_end : R.string.measurement_instruction;
            txtResult.setText(message);
            if (count == 4) showDimensions();
        }
    }

    private void showCalibrationDialog() {
        overlay.setMaximumPoints(0);
        final EditText distanceInput = new EditText(this);
        distanceInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        distanceInput.setHint(R.string.distance_hint);
        final Spinner unitSpinner = new Spinner(this);
        String[] units = getResources().getStringArray(R.array.measurement_units);
        unitSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, units));

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, 0, padding, 0);
        layout.addView(distanceInput);
        layout.addView(unitSpinner);

        new AlertDialog.Builder(this)
                .setTitle(R.string.calibration_dialog_title)
                .setMessage(R.string.calibration_dialog_message)
                .setView(layout)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.apply, (dialog, which) -> {
                    try {
                        float knownDistance = Float.parseFloat(distanceInput.getText().toString());
                        if (knownDistance <= 0) throw new NumberFormatException();
                        float pixelDistance = overlay.distanceBetween(0, 1);
                        pixelsPerUnit = MeasurementCalculator.pixelsPerUnit(pixelDistance, knownDistance);
                        selectedUnit = unitSpinner.getSelectedItem().toString();
                        calibrated = true;
                        mode = Mode.NONE;
                        overlay.setMaximumPoints(0);
                        txtResult.setText(getString(R.string.calibration_success, pixelsPerUnit, selectedUnit));
                        Toast.makeText(this, R.string.calibration_complete, Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException error) {
                        Toast.makeText(this, R.string.invalid_distance, Toast.LENGTH_LONG).show();
                        overlay.clearPoints();
                    }
                }).show();
    }

    private void showDimensions() {
        overlay.setMaximumPoints(0);
        float length = MeasurementCalculator.realDistance(overlay.distanceBetween(0, 1), pixelsPerUnit);
        float width = MeasurementCalculator.realDistance(overlay.distanceBetween(2, 3), pixelsPerUnit);
        float area = MeasurementCalculator.rectangularArea(length, width);
        mode = Mode.NONE;
        txtResult.setText(getString(R.string.dimension_result, length, selectedUnit, width, selectedUnit,
                area, selectedUnit, pixelsPerUnit, selectedUnit));
    }

    private void resetMeasurement() {
        mode = Mode.NONE;
        overlay.setMaximumPoints(0);
        overlay.clearPoints();
        txtResult.setText(calibrated ? getString(R.string.calibration_success, pixelsPerUnit, selectedUnit) : getString(R.string.results_placeholder));
    }

    private void undoPoint() {
        if (overlay.removeLastPoint()) {
            txtResult.setText(R.string.point_removed);
        } else {
            Toast.makeText(this, R.string.no_point_to_remove, Toast.LENGTH_SHORT).show();
        }
    }

    private void saveResult() {
        String result = txtResult.getText().toString();
        if (!calibrated || !result.contains(getString(R.string.length_label))) {
            Toast.makeText(this, R.string.nothing_to_save, Toast.LENGTH_SHORT).show();
            return;
        }
        String saved = DateFormat.getDateTimeInstance().format(new Date()) + "\nURI: " + selectedUri + "\n" + result;
        getSharedPreferences("measurements", MODE_PRIVATE).edit().putString("latest", saved).apply();
        Toast.makeText(this, R.string.results_saved, Toast.LENGTH_SHORT).show();
    }

    private void shareResult() {
        String result = txtResult.getText().toString();
        if (!calibrated || !result.contains(getString(R.string.length_label))) {
            Toast.makeText(this, R.string.nothing_to_share, Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_prefix) + "\n" + result), getString(R.string.share)));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelable("uri", selectedUri);
        outState.putFloat("scale", pixelsPerUnit);
        outState.putString("unit", selectedUnit);
        outState.putBoolean("calibrated", calibrated);
    }
}
