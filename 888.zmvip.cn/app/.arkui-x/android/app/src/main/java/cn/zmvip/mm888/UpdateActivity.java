package cn.zmvip.mm888;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

public class UpdateActivity extends Activity {
    private static final String TAG = "MM888Update";
    private static final String APK_MIME = "application/vnd.android.package-archive";
    private static final int MAX_BYTES = 200 * 1024 * 1024;

    private String downloadUrl = "";
    private String version = "";
    private String sha256 = "";
    private long expectedSize = 0L;

    private ProgressBar progressBar;
    private TextView percentText;
    private TextView statusText;
    private Button retryButton;

    private volatile boolean cancelled = false;
    private Thread worker;
    private File pendingInstall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        parseIntent();
        setContentView(buildView());
        if (downloadUrl.isEmpty()) {
            showError("更新地址无效");
            return;
        }
        startDownload();
    }

    private void parseIntent() {
        try {
            String raw = getIntent().getStringExtra("params");
            JSONObject params = new JSONObject(raw == null ? "{}" : raw);
            JSONObject nested = params.optJSONObject("parameters");
            if (nested != null) {
                params = nested;
            }
            downloadUrl = params.optString("url", params.optString("file_path", ""));
            version = params.optString("version", "");
            sha256 = params.optString("sha256", "");
            expectedSize = params.optLong("size", params.optLong("file_size", 0L));
        } catch (Exception err) {
            Log.e(TAG, "parse params failed", err);
        }
        if (downloadUrl.isEmpty()) {
            downloadUrl = getIntent().getStringExtra("url") == null ? "" : getIntent().getStringExtra("url");
            version = getIntent().getStringExtra("version") == null ? "" : getIntent().getStringExtra("version");
            sha256 = getIntent().getStringExtra("sha256") == null ? "" : getIntent().getStringExtra("sha256");
        }
    }

    private View buildView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(32), dp(24), dp(24));
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("APP 内更新");
        title.setTextColor(Color.rgb(33, 33, 33));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView versionText = new TextView(this);
        versionText.setText(version.isEmpty() ? "正在准备下载" : "新版本 v" + version);
        versionText.setTextColor(Color.rgb(117, 117, 117));
        versionText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        versionText.setGravity(Gravity.CENTER);
        versionText.setPadding(0, dp(8), 0, dp(24));
        root.addView(versionText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(1000);
        progressBar.setProgress(0);
        root.addView(progressBar, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(10)));

        percentText = new TextView(this);
        percentText.setText("0%");
        percentText.setTextColor(Color.rgb(33, 33, 33));
        percentText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        percentText.setGravity(Gravity.CENTER);
        percentText.setPadding(0, dp(18), 0, dp(6));
        root.addView(percentText);

        statusText = new TextView(this);
        statusText.setText("准备下载安装包…");
        statusText.setTextColor(Color.rgb(117, 117, 117));
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 0, 0, dp(24));
        root.addView(statusText);

        retryButton = new Button(this);
        retryButton.setText("继续下载");
        retryButton.setVisibility(View.GONE);
        retryButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                onRetry();
            }
        });
        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        retryParams.bottomMargin = dp(10);
        root.addView(retryButton, retryParams);

        Button cancelButton = new Button(this);
        cancelButton.setText("取消");
        cancelButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                cancelled = true;
                finish();
            }
        });
        root.addView(cancelButton, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        return root;
    }

    private void startDownload() {
        if (worker != null && worker.isAlive()) {
            return;
        }
        cancelled = false;
        pendingInstall = null;
        retryButton.setVisibility(View.GONE);
        statusText.setText("正在连接服务器…");
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                downloadLoop();
            }
        }, "mm888-update");
        worker.start();
    }

    private void downloadLoop() {
        File dir = new File(getExternalFilesDir(null), "updates");
        if (!dir.exists() && !dir.mkdirs()) {
            showError("无法创建下载目录");
            return;
        }
        String safeVersion = version.replaceAll("[^0-9A-Za-z._-]", "_");
        File apkFile = new File(dir, "mm888-" + (safeVersion.isEmpty() ? "update" : safeVersion) + ".apk");
        File partFile = new File(dir, apkFile.getName() + ".part");

        try {
            if (apkFile.exists() && expectedSize > 0 && apkFile.length() == expectedSize
                && (sha256.isEmpty() || sha256.equalsIgnoreCase(sha256(apkFile)))) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        percentText.setText("100%");
                        progressBar.setProgress(1000);
                    }
                });
                installApk(apkFile);
                return;
            }
            if (apkFile.exists() && expectedSize > 0 && apkFile.length() != expectedSize) {
                apkFile.delete();
            }
            for (int attempt = 0; attempt < 3 && !cancelled; attempt++) {
                try {
                    downloadOnce(partFile);
                    break;
                } catch (IOException err) {
                    if (cancelled) {
                        return;
                    }
                    if (attempt == 2) {
                        showError("网络中断，已暂停。点击「继续下载」将从断点续传。");
                        return;
                    }
                    updateStatus("网络中断，正在重试…");
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException ignored) {
                        return;
                    }
                }
            }
            if (cancelled) {
                return;
            }
            long length = partFile.length();
            if (expectedSize > 0 && length != expectedSize) {
                showError("安装包不完整，点击「继续下载」续传。");
                return;
            }
            if (!sha256.isEmpty() && !sha256.equalsIgnoreCase(sha256(partFile))) {
                partFile.delete();
                showError("安装包校验失败，请重试。");
                return;
            }
            if (apkFile.exists()) {
                apkFile.delete();
            }
            if (!partFile.renameTo(apkFile)) {
                showError("保存安装包失败");
                return;
            }
            updateStatus("下载完成，正在打开安装程序…");
            installApk(apkFile);
        } catch (Exception err) {
            Log.e(TAG, "download failed", err);
            showError("下载失败：" + err.getMessage());
        }
    }

    private void downloadOnce(File partFile) throws IOException {
        long existing = partFile.length();
        if (expectedSize > 0 && existing > expectedSize) {
            partFile.delete();
            existing = 0;
        }
        HttpURLConnection conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Accept-Encoding", "identity");
        if (existing > 0) {
            conn.setRequestProperty("Range", "bytes=" + existing + "-");
        }
        int code = conn.getResponseCode();
        if (code == 416) {
            partFile.delete();
            throw new IOException("断点已失效");
        }
        if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
            throw new IOException("服务器返回 " + code);
        }
        if (code == HttpURLConnection.HTTP_OK && existing > 0) {
            existing = 0;
        }
        long total = expectedSize;
        if (total <= 0) {
            long contentLength = conn.getContentLengthLong();
            if (contentLength > 0) {
                total = existing + contentLength;
            }
        }
        InputStream input = conn.getInputStream();
        FileOutputStream output = new FileOutputStream(partFile, existing > 0 && code == HttpURLConnection.HTTP_PARTIAL);
        byte[] buffer = new byte[64 * 1024];
        long done = existing;
        long lastUpdate = 0;
        int read;
        try {
            while ((read = input.read(buffer)) != -1) {
                if (cancelled) {
                    throw new IOException("已取消");
                }
                output.write(buffer, 0, read);
                done += read;
                if (done > MAX_BYTES) {
                    throw new IOException("安装包超过大小限制");
                }
                long now = System.nanoTime();
                if (now - lastUpdate > 200000000L) {
                    lastUpdate = now;
                    updateProgress(done, total);
                }
            }
        } finally {
            try {
                output.flush();
                output.close();
            } catch (IOException ignored) {
            }
            try {
                input.close();
            } catch (IOException ignored) {
            }
            conn.disconnect();
        }
        updateProgress(done, total);
        if (expectedSize > 0 && done < expectedSize) {
            throw new IOException("连接已断开");
        }
    }

    private void updateProgress(final long done, final long total) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (total > 0) {
                    int value = (int) Math.min(1000L, done * 1000L / total);
                    progressBar.setProgress(value);
                    percentText.setText((value / 10) + "%");
                }
                statusText.setText(prettySize(done) + (total > 0 ? " / " + prettySize(total) : ""));
            }
        });
    }

    private void updateStatus(final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                statusText.setText(message);
            }
        });
    }

    private void showError(final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                statusText.setText(message);
                retryButton.setVisibility(View.VISIBLE);
                retryButton.setEnabled(true);
            }
        });
    }

    private void onRetry() {
        if (pendingInstall != null && pendingInstall.exists()) {
            installApk(pendingInstall);
            return;
        }
        startDownload();
    }

    private void installApk(final File apkFile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            && !getPackageManager().canRequestPackageInstalls()) {
            pendingInstall = apkFile;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    statusText.setText("请允许安装未知应用，然后点击「继续安装」");
                    retryButton.setText("继续安装");
                    retryButton.setVisibility(View.VISIBLE);
                }
            });
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
                startActivity(settings);
            } catch (Exception err) {
                Toast.makeText(this, "请在系统设置中允许安装未知应用", Toast.LENGTH_LONG).show();
            }
            return;
        }
        Uri uri = new Uri.Builder()
            .scheme("content")
            .authority(getPackageName() + ".apkprovider")
            .appendPath(apkFile.getName())
            .build();
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, APK_MIME);
        intent.setClipData(ClipData.newRawUri("apk", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    statusText.setText("已打开安装程序");
                    retryButton.setText("重新安装");
                    retryButton.setVisibility(View.VISIBLE);
                }
            });
        } catch (Exception err) {
            pendingInstall = apkFile;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    statusText.setText("无法打开安装程序，请重试");
                    retryButton.setText("重新安装");
                    retryButton.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    @Override
    protected void onDestroy() {
        cancelled = true;
        if (worker != null) {
            worker.interrupt();
        }
        super.onDestroy();
    }

    private String sha256(File file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            FileInputStream input = new FileInputStream(file);
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            input.close();
            byte[] bytes = digest.digest();
            StringBuilder builder = new StringBuilder();
            for (byte b : bytes) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (Exception err) {
            return "";
        }
    }

    private String prettySize(long bytes) {
        if (bytes >= 1024L * 1024L) {
            return String.format("%.1f MB", bytes / 1024.0 / 1024.0);
        }
        return String.format("%.1f KB", bytes / 1024.0);
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
