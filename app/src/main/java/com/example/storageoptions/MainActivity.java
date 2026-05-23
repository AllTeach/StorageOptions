package com.example.storageoptions;

import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private ImageView imageView;
    private Button btnChoose;
    private Button btnUpload;
    private TextView txtStatus;
    private TextView txtUrl;

    private Uri selectedImageUri;
    private static final String CLOUD_NAME = "YOUR_CLOUD_NAME"; // Replace with your Cloudinary cloud name
    private static final String UPLOAD_PRESET = "YOUR_UPLOAD_PRESET"; // Replace with your unsigned upload preset

    private final ActivityResultLauncher<String> imagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    imageView.setImageURI(uri);
                    txtStatus.setText("Image selected");
                    txtUrl.setText("");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        imageView = findViewById(R.id.imageView);
        btnChoose = findViewById(R.id.btnChoose);
        btnUpload = findViewById(R.id.btnUpload);
        txtStatus = findViewById(R.id.txtStatus);
        txtUrl = findViewById(R.id.txtUrl);


        imageView.setImageResource(R.drawable.img);

        initCloudinary();

        btnChoose.setOnClickListener(v -> chooseImage());
        btnUpload.setOnClickListener(v -> uploadImage());

        imageView.setOnClickListener(v -> chooseImage());
    }

    private void initCloudinary() {
        try {
            Map<String, String> config = new HashMap<>();
            config.put("cloud_name", CLOUD_NAME);
            MediaManager.init(this, config);
        } catch (IllegalStateException e) {
            // MediaManager may already be initialized if activity recreated
        }
    }

    private void chooseImage() {
        imagePickerLauncher.launch("image/*");
    }

    private void uploadImage() {
        if (selectedImageUri == null) {
            Toast.makeText(this, "Please choose an image first", Toast.LENGTH_SHORT).show();
            return;
        }

        txtStatus.setText("Starting upload...");

        MediaManager.get().upload(selectedImageUri)
                .unsigned(UPLOAD_PRESET)
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                        runOnUiThread(() -> txtStatus.setText("Upload started"));
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        runOnUiThread(() ->
                                txtStatus.setText("Uploading: " + bytes + " / " + totalBytes));
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        runOnUiThread(() -> {
                            txtStatus.setText("Upload successful");
                            Object secureUrl = resultData.get("secure_url");
                            if (secureUrl != null) {
                                txtUrl.setText(secureUrl.toString());
                            } else {
                                txtUrl.setText("Upload succeeded, but no URL found");
                            }
                        });
                    }



                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        runOnUiThread(() ->
                                txtStatus.setText("Upload error: " + error.getDescription()));
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                        runOnUiThread(() ->
                                txtStatus.setText("Upload rescheduled: " + error.getDescription()));
                    }
                })
                .dispatch();
    }
}