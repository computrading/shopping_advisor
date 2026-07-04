package net.movitrak.barcodescanner;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.media.Image;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera. view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.barcode.BarcodeScanner;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private ProcessCameraProvider cameraProvider;
    private Preview preview;
    private CameraSelector cameraSelector;
    private ExecutorService cameraExecutor;
    private PreviewView previewView;
    private TextView resultTextView;
    private Button scanButton;
    private static final int CAMERA_PERMISSION_REQUEST = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        previewView = findViewById(R.id.previewView);
        resultTextView = findViewById(R.id.resultTextView);

        cameraExecutor = Executors.newSingleThreadExecutor();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA},
                    CAMERA_PERMISSION_REQUEST);
        }

        Button scanButton = findViewById(R.id.scanButton);
        scanButton.setOnClickListener(v -> {
            scanButton.setEnabled(false); // disattiva
            startBarcodeDetection(() -> scanButton.setEnabled(true)); // riattiva dopo
        });
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                preview = new Preview.Builder().build();
                cameraSelector = new CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                        .build();

                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview);

            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void startBarcodeDetection(Runnable onComplete) {
        BarcodeScanner scanner = BarcodeScanning.getClient();

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        imageAnalysis.setAnalyzer(cameraExecutor, imageProxy -> {
            @SuppressLint("UnsafeOptInUsageError")
            Image mediaImage = imageProxy.getImage();
            if (mediaImage != null) {
                InputImage image = InputImage.fromMediaImage(mediaImage, imageProxy.getImageInfo().getRotationDegrees());

                scanner.process(image)
                        .addOnSuccessListener(barcodes -> {
                            for (Barcode barcode : barcodes) {
                                String rawValue = barcode.getRawValue();
                                if (rawValue != null) {
                                    fetchProductInfo(rawValue);
                                    imageAnalysis.clearAnalyzer();  // ferma dopo uno scan
                                    onComplete.run();               // riattiva bottone
                                    break;
                                }
                            }
                        })
                        .addOnFailureListener(Throwable::printStackTrace)
                        .addOnCompleteListener(task -> imageProxy.close());
            } else {
                imageProxy.close();
            }
        });

        cameraProvider.unbindAll();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
    }

    private void fetchProductInfo(String barcode) {
        new Thread(() -> {
            try {
                URL url = new URL("https://world.openfoodfacts.org/api/v0/product/" + barcode + ".json");
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");

                BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                StringBuilder result = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }
                reader.close();

                JSONObject response = new JSONObject(result.toString());

                if (response.getInt("status") == 1) {
                    JSONObject product = response.getJSONObject("product");

                    String name = product.optString("product_name", "Unknown name");
                    String brand = product.optString("brands", "Unknown brand");
                    String categories = product.optString("categories", "Unknown categories");

                    StringBuilder displayInfo = new StringBuilder();
                    displayInfo.append("🧾 ").append(name).append("\n");
                    displayInfo.append("🏷️ ").append(brand).append("\n");
                    //displayInfo.append("📦 ").append(categories).append("\n\n");

                    String deviceLanguage = Locale.getDefault().getLanguage();
                    String prompt;

                    switch (deviceLanguage) {
                            case "it":
                            // Prompt per la recensione
                            prompt = "Scrivi recensione obbiettiva di 5 righe per questo prodotto alimentare" +
                                    " Nome: " + name +
                                    " Marca: " + brand +
                                    " Categorie: " + categories +
                                    " che sia utile per decidere se compare o meno  il prodotto La risposta deve essere in italiano";
                            break;
                            case "es":
                            // Prompt per la recensione
                            prompt = "escribe recension objectiva de 5 lineas para este producto de comida" +
                                    " Nombre: " + name +
                                    " Marca: " + brand +
                                    " Categorias: " + categories +
                                    " que sea util para decidir si comparrlo o menos La respuesta debe ser en idioma es";
                            break;
                            default:
                            // Prompt per la recensione
                            prompt = "write a honest review in 5 lines about this food product" +
                                    " Name: " + name +
                                    " Brand: " + brand +
                                    " Categories: " + categories +
                                    " useful to decide whather to buy it or not answer in english language";
                    }

                    // Chiave API
                    String openaiApiKey = BuildConfig.OPENAI_API_KEY;
                    
                    
                    // Connessione all'API OpenAI
                    URL aiUrl = new URL("https://api.openai.com/v1/chat/completions");
                    HttpURLConnection aiConn = (HttpURLConnection) aiUrl.openConnection();
                    aiConn.setRequestMethod("POST");
                    aiConn.setRequestProperty("Authorization", "Bearer " + openaiApiKey);
                    aiConn.setRequestProperty("Content-Type", "application/json");
                    aiConn.setDoOutput(true);

                    JSONObject requestBody = new JSONObject();
                    requestBody.put("model", "gpt-3.5-turbo");
                    requestBody.put("messages", new JSONArray()
                            .put(new JSONObject().put("role", "user").put("content", prompt)));
                    requestBody.put("max_tokens", 300);

                    OutputStreamWriter writer = new OutputStreamWriter(aiConn.getOutputStream());
                    writer.write(requestBody.toString());
                    writer.flush();
                    writer.close();

                    BufferedReader aiReader = new BufferedReader(new InputStreamReader(aiConn.getInputStream()));
                    StringBuilder aiResult = new StringBuilder();
                    String aiLine;
                    while ((aiLine = aiReader.readLine()) != null) {
                        aiResult.append(aiLine);
                    }
                    aiReader.close();

                    JSONObject aiResponse = new JSONObject(aiResult.toString());
                    String reviewEn = aiResponse.getJSONArray("choices")
                            .getJSONObject(0).getJSONObject("message").getString("content");

                    runOnUiThread(() -> {
                        displayInfo.append("🗣️ Recensione:\n").append(reviewEn);
                        resultTextView.setText(displayInfo.toString());
                    });

                } else {
                    runOnUiThread(() -> resultTextView.setText("❌ Prodotto non trovato."));
                }
            } catch (Exception e) {
                runOnUiThread(() -> resultTextView.setText("Errore: " + e.getMessage()));
            }
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST &&
                grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            resultTextView.setText("Permesso fotocamera negato");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
    }
}

