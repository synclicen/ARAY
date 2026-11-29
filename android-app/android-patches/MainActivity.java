package com.aray.booth;

import android.os.Bundle;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.graphics.Color;
import android.webkit.WebView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private static final int CAMERA_PERMISSION_REQUEST = 1001;
    private static final int STORAGE_PERMISSION_REQUEST = 1002;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        // v4.7.3: Register native DriveBackup plugin BEFORE super.onCreate
        // Plugin uses Android Storage Access Framework (SAF) for Google Drive
        // auto-upload — same approach as Saatiril-Andro
        registerPlugin(DriveBackupPlugin.class);
        // v4.7.42: Register native Camera2 plugin for USB capture card support
        registerPlugin(Camera2NativePlugin.class);
        // v4.7.47: Register UVC camera plugin for USB capture card (libuvccamera)
        registerPlugin(UVCCameraNativePlugin.class);
        // v4.8.0: Register PTP camera plugin for direct USB DSLR access (no capture card)
        // Talks PTP protocol over USB Host API — supports Canon/Nikon/Sony/Fuji/etc.
        registerPlugin(PTPCameraNativePlugin.class);

        super.onCreate(savedInstanceState);

        // v4.7.104: Keep screen on + anti-sleep — prevents camera hang on screen off.
        // FLAG_KEEP_SCREEN_ON prevents screen from turning off (no sleep).
        // This is critical for event booths — screen must stay on for 5000+ visitors.
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // v4.7.51: Make WebView background transparent so the native TextureView
        // (UVCCameraNativePlugin's preview surface, added at index 0 of rootView —
        // i.e., BEHIND the WebView) shows through when body.aray-uvc-active CSS
        // class is applied. Without this, WebView draws an opaque white background
        // and the UVC camera preview is invisible.
        try {
            WebView webView = this.bridge.getWebView();
            if (webView != null) {
                webView.setBackgroundColor(Color.TRANSPARENT);
            }
        } catch (Exception e) {
            android.util.Log.w("ARAY", "Failed to set WebView transparent: " + e.getMessage());
        }

        // Request camera permission at startup — required for getUserMedia() in WebView
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                new String[] { Manifest.permission.CAMERA },
                CAMERA_PERMISSION_REQUEST);
        }

        // v4.7.0: Request storage permissions for Documents/ARAY folder access
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    new String[] {
                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    },
                    STORAGE_PERMISSION_REQUEST);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            android.util.Log.i("ARAY", "Camera permission granted: " + granted);
        } else if (requestCode == STORAGE_PERMISSION_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            android.util.Log.i("ARAY", "Storage permission granted: " + granted);
        }
    }

    // v4.7.104: Anti-minimize — prevent app from being sent to background.
    // When user tries to minimize (Home button), app stays in foreground.
    // This prevents camera disconnection when accidentally tapping Home.
    @Override
    public void onBackPressed() {
        // Do nothing — prevent back button from minimizing
    }
}

