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

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.UUID;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private volatile String receivedSource = "";
    private volatile String transferStatus = "idle";
    private ServerSocket wifiServer;
    private BluetoothServerSocket bluetoothServer;
    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private volatile String screenCaptureBase64 = "";
    private volatile String screenCaptureStatus = "idle";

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

    public class TransferBridge {
        @JavascriptInterface
        public String getWifiAddress() {
            try {
                Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
                while (interfaces.hasMoreElements()) {
                    NetworkInterface ni = interfaces.nextElement();
                    if (!ni.isUp() || ni.isLoopback()) continue;
                    Enumeration<InetAddress> addrs = ni.getInetAddresses();
                    while (addrs.hasMoreElements()) {
                        InetAddress addr = addrs.nextElement();
                        if (!addr.isLoopbackAddress() && addr.getHostAddress() != null && addr.getHostAddress().indexOf(':') < 0) return addr.getHostAddress();
                    }
                }
            } catch (Exception ignored) {}
            return "";
        }

        @JavascriptInterface
        public String startWifiReceive() {
            stopWifiReceive();
            transferStatus = "wifi-listening";
            new Thread(() -> {
                try {
                    wifiServer = new ServerSocket(8765);
                    wifiServer.setSoTimeout(120000);
                    Socket socket = wifiServer.accept();
                    socket.setSoTimeout(10000);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    StringBuilder raw = new StringBuilder();
                    char[] buf = new char[4096];
                    int n;
                    while ((n = reader.read(buf)) != -1) {
                        raw.append(buf, 0, n);
                        if (raw.length() > 200000) break;
                    }
                    String body = raw.toString();
                    int split = body.indexOf("\r\n\r\n");
                    if (split >= 0) body = body.substring(split + 4);
                    if (body.contains("text=")) {
                        int start = body.indexOf("text=") + 5;
                        int end = body.indexOf('&', start);
                        body = URLDecoder.decode(end >= 0 ? body.substring(start, end) : body.substring(start), "UTF-8");
                    }
                    receivedSource = body.trim();
                    transferStatus = "wifi-received";
                    OutputStream os = socket.getOutputStream();
                    os.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\n\r\nSeraphiym source received".getBytes(StandardCharsets.UTF_8));
                    os.flush();
                    socket.close();
                } catch (Exception e) {
                    transferStatus = "wifi-error: " + safe(e.getMessage());
                } finally {
                    stopWifiReceive();
                }
            }).start();
            String ip = getWifiAddress();
            return ip.isEmpty() ? "http://phone-ip:8765/source" : "http://" + ip + ":8765/source";
        }

        @JavascriptInterface
        public void stopWifiReceive() {
            try { if (wifiServer != null) wifiServer.close(); } catch (Exception ignored) {}
            wifiServer = null;
        }

        @JavascriptInterface
        public String openBluetoothPairing() {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, 21));
                return "permission-requested";
            }
            runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
            return "pairing-opened";
        }

        @JavascriptInterface
        public String startBluetoothReceive() {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, 21));
                return "permission-requested";
            }
            BluetoothManager manager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter = manager != null ? manager.getAdapter() : BluetoothAdapter.getDefaultAdapter();
            if (adapter == null || !adapter.isEnabled()) return "bluetooth-off";
            transferStatus = "bluetooth-listening";
            new Thread(() -> {
                try {
                    bluetoothServer = adapter.listenUsingRfcommWithServiceRecord("SeraphiymSource", UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
                    BluetoothSocket socket = bluetoothServer.accept(120000);
                    InputStream is = socket.getInputStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        if (out.size() > 200000) break;
                    }
                    receivedSource = out.toString("UTF-8").trim();
                    transferStatus = "bluetooth-received";
                    socket.close();
                } catch (Exception e) {
                    transferStatus = "bluetooth-error: " + safe(e.getMessage());
                } finally {
                    try { if (bluetoothServer != null) bluetoothServer.close(); } catch (Exception ignored) {}
                    bluetoothServer = null;
                }
            }).start();
            return "bluetooth-listening";
        }

        @JavascriptInterface
        public String getReceivedSource() {
            String value = receivedSource;
            receivedSource = "";
            return value;
        }

        @JavascriptInterface
        public String getTransferStatus() { return transferStatus; }
    }

    public class ScreenshareBridge {
        @JavascriptInterface
        public String startScreenshare() {
            screenCaptureStatus = "requested";
            runOnUiThread(() -> {
                MediaProjectionManager manager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
                startActivityForResult(manager.createScreenCaptureIntent(), 44);
            });
            return "requested";
        }

        @JavascriptInterface
        public String getScreenCapture() {
            String value = screenCaptureBase64;
            screenCaptureBase64 = "";
            return value;
        }

        @JavascriptInterface
        public String getScreenStatus() { return screenCaptureStatus; }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 42 && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            fileCallback = null;
            return;
        }
        if (requestCode == 44) {
            if (resultCode != RESULT_OK || data == null) {
                screenCaptureStatus = "denied";
                return;
            }
            try {
                MediaProjectionManager manager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
                mediaProjection = manager.getMediaProjection(resultCode, data);
                DisplayMetrics metrics = new DisplayMetrics();
                getWindowManager().getDefaultDisplay().getMetrics(metrics);
                int width = Math.max(320, metrics.widthPixels / 2);
                int height = Math.max(480, metrics.heightPixels / 2);
                imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
                virtualDisplay = mediaProjection.createVirtualDisplay("SeraphiymScreenshare", width, height, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader.getSurface(), null, null);
                screenCaptureStatus = "capturing";
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    try {
                        Image image = imageReader.acquireLatestImage();
                        if (image == null) {
                            screenCaptureStatus = "no-frame";
                            return;
                        }
                        Image.Plane plane = image.getPlanes()[0];
                        ByteBuffer buffer = plane.getBuffer();
                        int pixelStride = plane.getPixelStride();
                        int rowStride = plane.getRowStride();
                        int rowPadding = rowStride - pixelStride * width;
                        Bitmap bitmap = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888);
                        bitmap.copyPixelsFromBuffer(buffer);
                        Bitmap cropped = Bitmap.createBitmap(bitmap, 0, 0, width, height);
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        cropped.compress(Bitmap.CompressFormat.JPEG, 82, out);
                        screenCaptureBase64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
                        screenCaptureStatus = "ready";
                        image.close();
                    } catch (Exception e) {
                        screenCaptureStatus = "error: " + safe(e.getMessage());
                    } finally {
                        try { if (virtualDisplay != null) virtualDisplay.release(); } catch (Exception ignored) {}
                        try { if (imageReader != null) imageReader.close(); } catch (Exception ignored) {}
                        try { if (mediaProjection != null) mediaProjection.stop(); } catch (Exception ignored) {}
                    }
                }, 900);
            } catch (Exception e) {
                screenCaptureStatus = "error: " + safe(e.getMessage());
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
        webView.addJavascriptInterface(new TransferBridge(), "AndroidTransfer");
        webView.addJavascriptInterface(new ScreenshareBridge(), "AndroidScreenshare");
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
