package app.seraphiym.studio;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.media.RingtoneManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;

    public class Saver {
        @JavascriptInterface
        public void saveBase64(String name, String b64) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(MediaStore.Downloads.MIME_TYPE, mimeFor(name));
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IllegalStateException("Downloads entry could not be created");
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Downloads file could not be opened");
                    os.write(data);
                }
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Saved to Downloads: " + name, Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Save failed: " + safe(e.getMessage()), Toast.LENGTH_LONG).show());
            }
        }

        private String mimeFor(String name) {
            String n = name == null ? "" : name.toLowerCase();
            if (n.endsWith(".png")) return "image/png";
            if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
            if (n.endsWith(".webm")) return "video/webm";
            if (n.endsWith(".mp4")) return "video/mp4";
            if (n.endsWith(".mp3")) return "audio/mpeg";
            if (n.endsWith(".wav")) return "audio/wav";
            if (n.endsWith(".epub")) return "application/epub+zip";
            if (n.endsWith(".json")) return "application/json";
            if (n.endsWith(".txt") || n.endsWith(".md")) return "text/plain";
            return "application/octet-stream";
        }
    }


    public class RingtoneBridge {
        @JavascriptInterface
        public String setRingtone(String name, String b64) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                String safeName = (name == null || name.trim().isEmpty()) ? "Seraphiym Ringtone" : name.trim();
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Audio.Media.DISPLAY_NAME, safeName + ".wav");
                cv.put(MediaStore.Audio.Media.TITLE, safeName);
                cv.put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav");
                cv.put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES);
                cv.put(MediaStore.Audio.Media.IS_RINGTONE, true);
                cv.put(MediaStore.Audio.Media.IS_NOTIFICATION, false);
                cv.put(MediaStore.Audio.Media.IS_ALARM, false);
                if (Build.VERSION.SDK_INT >= 29) cv.put(MediaStore.Audio.Media.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IllegalStateException("Ringtone entry could not be created");
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Ringtone file could not be opened");
                    os.write(data);
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.Audio.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, done, null, null);
                }
                if (Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(MainActivity.this)) {
                    RingtoneManager.setActualDefaultRingtoneUri(MainActivity.this, RingtoneManager.TYPE_RINGTONE, uri);
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Ringtone set: " + safeName, Toast.LENGTH_LONG).show());
                    return "set";
                } else {
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "Ringtone saved. Allow modify system settings to set it.", Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    });
                    return "permission";
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Ringtone failed: " + safe(e.getMessage()), Toast.LENGTH_LONG).show());
                return "error: " + safe(e.getMessage());
            }
        }
    }

    public class WallpaperBridge {
        @JavascriptInterface
        public void setWallpaper(String b64) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (bitmap == null) throw new IllegalStateException("Picture could not be read");
                WallpaperManager.getInstance(MainActivity.this).setBitmap(bitmap);
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Phone wallpaper set", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Wallpaper failed: " + safe(e.getMessage()), Toast.LENGTH_LONG).show());
            }
        }
    }
    public class Permissions {
        @JavascriptInterface
        public String requestMic() {
            if (Build.VERSION.SDK_INT < 23) return "granted";
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return "granted";
            runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7));
            return "requested";
        }

        @JavascriptInterface
        public boolean micGranted() {
            return Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        }

        @JavascriptInterface
        public String requestCamera() {
            if (Build.VERSION.SDK_INT < 23) return "granted";
            if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) return "granted";
            runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, 8));
            return "requested";
        }

        @JavascriptInterface
        public boolean cameraGranted() {
            return Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        }
    }

    public class SystemBridge {
        @JavascriptInterface
        public String getSystemInfo() {
            try {
                Intent batt = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int level = batt != null ? batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) : -1;
                int scale = batt != null ? batt.getIntExtra(BatteryManager.EXTRA_SCALE, 100) : 100;
                int status = batt != null ? batt.getIntExtra(BatteryManager.EXTRA_STATUS, -1) : -1;
                int pct = scale > 0 ? (int) (100f * level / scale) : -1;
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;

                StatFs fs = new StatFs(getFilesDir().getAbsolutePath());
                long free = fs.getAvailableBytes();
                long total = fs.getTotalBytes();

                ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);

                String net = "offline";
                ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
                Network n = cm.getActiveNetwork();
                if (n != null) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                    if (nc != null) {
                        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) net = "Wi-Fi";
                        else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) net = "Mobile data";
                        else net = "Connected";
                    }
                }

                return "{"
                        + "\"model\":\"" + json(Build.MODEL) + "\","
                        + "\"maker\":\"" + json(Build.MANUFACTURER) + "\","
                        + "\"android\":\"" + json(Build.VERSION.RELEASE) + "\","
                        + "\"sdk\":" + Build.VERSION.SDK_INT + ","
                        + "\"battery\":" + pct + ","
                        + "\"charging\":" + charging + ","
                        + "\"storageFree\":" + free + ","
                        + "\"storageTotal\":" + total + ","
                        + "\"ramFree\":" + mi.availMem + ","
                        + "\"ramTotal\":" + mi.totalMem + ","
                        + "\"cores\":" + Runtime.getRuntime().availableProcessors() + ","
                        + "\"network\":\"" + json(net) + "\","
                        + "\"uptimeMs\":" + SystemClock.elapsedRealtime()
                        + "}";
            } catch (Exception e) {
                return "{\"error\":\"" + json(safe(e.getMessage())) + "\"}";
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setSafeBrowsingEnabled(true);

        webView.addJavascriptInterface(new Saver(), "AndroidSaver");
        webView.addJavascriptInterface(new SystemBridge(), "AndroidSystem");
        webView.addJavascriptInterface(new Permissions(), "AndroidPermissions");
        webView.addJavascriptInterface(new RingtoneBridge(), "AndroidRingtone");
        webView.addJavascriptInterface(new WallpaperBridge(), "AndroidWallpaper");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                boolean micGranted = Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
                boolean cameraGranted = Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
                boolean needsCamera = false;
                boolean needsMic = false;
                for (String resource : request.getResources()) {
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) needsCamera = true;
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) needsMic = true;
                }
                if ((!needsCamera || cameraGranted) && (!needsMic || micGranted)) {
                    request.grant(request.getResources());
                } else {
                    requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, 8);
                    request.deny();
                }
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), 42);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 42 && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String json(String value) {
        return safe(value).replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
