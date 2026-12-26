package cn.zmvip.z888.ui.profile;

import android.Manifest;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.AppVersion;

public class AboutActivity extends BaseActivity {
    
    private TextView tvVersion;
    private TextView tvUpdateStatus;
    private TextView tvUpdateInfo;
    private TextView tvCopyright;
    private TextView tvWebsite;
    private MaterialButton btnCheckUpdate;
    private MaterialButton btnDownload;
    private ProgressBar progressBar;
    private TextView tvDownloadProgress;
    
    private AppVersion latestVersion;
    private long downloadId = -1;
    private DownloadManager downloadManager;
    private DownloadCompleteReceiver downloadReceiver;
    private ExecutorService executor;
    private ActivityResultLauncher<String> requestPermissionLauncher;
    private ActivityResultLauncher<Intent> installPermissionLauncher;
    private File pendingApkFile;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        
        requestPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        startDownload();
                    } else {
                        Toast.makeText(this, "需要存储权限才能下载", Toast.LENGTH_SHORT).show();
                    }
                }
        );
        
        installPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (pendingApkFile != null && pendingApkFile.exists()) {
                        installApk(pendingApkFile);
                    }
                }
        );
        
        executor = Executors.newSingleThreadExecutor();
        
        // 删除之前的APK文件
        deleteApkIfExists();
        
        initViews();
        setupListeners();
        displayCurrentVersion();
        loadSystemConfig();
        checkMmUpdate();
        
        downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        downloadReceiver = new DownloadCompleteReceiver();
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(downloadReceiver, filter);
        }
    }
    
    private void initViews() {
        ImageView ivBack = findViewById(R.id.ivBack);
        tvVersion = findViewById(R.id.tvVersion);
        tvUpdateStatus = findViewById(R.id.tvUpdateStatus);
        tvUpdateInfo = findViewById(R.id.tvUpdateInfo);
        tvCopyright = findViewById(R.id.tvCopyright);
        tvWebsite = findViewById(R.id.tvWebsite);
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate);
        btnDownload = findViewById(R.id.btnDownload);
        progressBar = findViewById(R.id.progressBar);
        tvDownloadProgress = findViewById(R.id.tvDownloadProgress);
        
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        
        if (tvWebsite != null) {
            tvWebsite.setOnClickListener(v -> {
                Intent intent = new Intent(AboutActivity.this, cn.zmvip.z888.ui.main.WebViewActivity.class);
                intent.putExtra("url", "https://888.zmvip.cn");
                intent.putExtra("title", "官方网站");
                startActivity(intent);
            });
        }
    }
    
    private void setupListeners() {
        btnCheckUpdate.setOnClickListener(v -> checkUpdate());
        btnDownload.setOnClickListener(v -> downloadUpdate());
    }
    
    private void displayCurrentVersion() {
        try {
            String versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            tvVersion.setText("版本 " + versionName);
        } catch (Exception e) {
            tvVersion.setText("版本 1.0.0");
        }
    }
    
    private void loadSystemConfig() {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getSystemConfig();
                
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    Map<String, String> settings = null;
                    try {
                        Object settingsObj = data.get("settings");
                        if (settingsObj != null && settingsObj instanceof Map) {
                            Map<?, ?> tempSettings = (Map<?, ?>) settingsObj;
                            settings = new java.util.HashMap<>();
                            for (Map.Entry<?, ?> entry : tempSettings.entrySet()) {
                                Object key = entry.getKey();
                                Object value = entry.getValue();
                                if (key instanceof String && value instanceof String) {
                                    settings.put((String) key, (String) value);
                                }
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    
                    String yearRange = null;
                    try {
                        Object yearRangeObj = data.get("year_range");
                        if (yearRangeObj != null) {
                            yearRange = yearRangeObj.toString();
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    
                    final Map<String, String> finalSettings = settings;
                    final String finalYearRange = yearRange;
                    
                    runOnUiThread(() -> {
                        if (finalSettings != null) {
                            try {
                                StringBuilder copyrightText = new StringBuilder();
                                String copyrightOwner = finalSettings.get("copyright_owner");
                                if (copyrightOwner == null || copyrightOwner.isEmpty()) {
                                    copyrightOwner = "MM股票复盘管理系统";
                                }
                                copyrightText.append("Copyright © ").append(finalYearRange != null ? finalYearRange : "2024").append(" ").append(copyrightOwner).append(" All Rights Reserved.");
                                
                                String icpNumber = finalSettings.get("icp_number");
                                if (icpNumber != null && !icpNumber.isEmpty()) {
                                    copyrightText.append("\n").append(icpNumber);
                                }
                                
                                String policeIcpNumber = finalSettings.get("police_icp_number");
                                if (policeIcpNumber != null && !policeIcpNumber.isEmpty()) {
                                    if (icpNumber != null && !icpNumber.isEmpty()) {
                                        copyrightText.append(" | ");
                                    }
                                    copyrightText.append(policeIcpNumber);
                                }
                                
                                tvCopyright.setText(copyrightText.toString());
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void checkMmUpdate() {
        executor.execute(() -> {
            try {
                ApiResponse<cn.zmvip.z888.model.MmAppLatest> response = ApiService.getMmAppLatest();
                if (response == null || !response.isSuccess() || response.getData() == null) {
                    return;
                }
                cn.zmvip.z888.model.MmAppRelease release = response.getData().getRelease();
                if (release == null || release.getFileUrl() == null || release.getFileUrl().isEmpty()) {
                    return;
                }
                int currentCode = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
                String currentName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                boolean newer = release.getBuild() > currentCode;
                if (!newer && release.getBuild() <= 0 && release.getVersion() != null) {
                    newer = isNewerVersion(currentName, release.getVersion());
                }
                if (!newer) {
                    return;
                }
                final String url = release.getFileUrl().startsWith("http")
                        ? release.getFileUrl()
                        : "https://888.zmvip.cn" + release.getFileUrl();
                final String version = release.getVersion();
                final String changelog = release.getChangelog() == null ? "" : release.getChangelog();
                runOnUiThread(() -> {
                    try {
                        new AlertDialog.Builder(AboutActivity.this)
                                .setTitle("MM 推送新客户端")
                                .setMessage("版本 " + version + (changelog.isEmpty() ? "" : "\n\n" + changelog))
                                .setPositiveButton("下载", (dialog, which) -> {
                                    try {
                                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                                    } catch (Exception e) {
                                        Toast.makeText(AboutActivity.this, "打开下载链接失败", Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton("稍后", null)
                                .show();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private void checkUpdate() {
        try {
            if (tvUpdateStatus != null) {
                tvUpdateStatus.setText("检查中...");
            }
            if (btnCheckUpdate != null) {
                btnCheckUpdate.setEnabled(false);
            }
            if (progressBar != null) {
                progressBar.setVisibility(View.VISIBLE);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        executor.execute(() -> {
            try {
                ApiResponse<AppVersion> response = ApiService.getAppInfo();
                
                runOnUiThread(() -> {
                    try {
                        if (progressBar != null) {
                            progressBar.setVisibility(View.GONE);
                        }
                        if (btnCheckUpdate != null) {
                            btnCheckUpdate.setEnabled(true);
                        }
                        
                        if (response != null && response.isSuccess() && response.getData() != null) {
                            latestVersion = response.getData();
                            handleUpdateCheck(latestVersion);
                        } else {
                            if (tvUpdateStatus != null) {
                                tvUpdateStatus.setText("检查失败");
                            }
                            if (tvUpdateInfo != null) {
                                tvUpdateInfo.setText(response != null ? response.getMessage() : "网络错误");
                            }
                        }
                    } catch (Exception e) {
                        try {
                            if (progressBar != null) {
                                progressBar.setVisibility(View.GONE);
                            }
                            if (btnCheckUpdate != null) {
                                btnCheckUpdate.setEnabled(true);
                            }
                            if (tvUpdateStatus != null) {
                                tvUpdateStatus.setText("检查失败");
                            }
                            if (tvUpdateInfo != null) {
                                tvUpdateInfo.setText(e.getMessage() != null ? e.getMessage() : "未知错误");
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    try {
                        if (progressBar != null) {
                            progressBar.setVisibility(View.GONE);
                        }
                        if (btnCheckUpdate != null) {
                            btnCheckUpdate.setEnabled(true);
                        }
                        if (tvUpdateStatus != null) {
                            tvUpdateStatus.setText("检查失败");
                        }
                        if (tvUpdateInfo != null) {
                            tvUpdateInfo.setText(e.getMessage() != null ? e.getMessage() : "未知错误");
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                });
            }
        });
    }
    
    private void handleUpdateCheck(AppVersion version) {
        try {
            if (version == null) {
                if (tvUpdateStatus != null) {
                    tvUpdateStatus.setText("检查失败");
                }
                if (tvUpdateInfo != null) {
                    tvUpdateInfo.setText("版本信息为空");
                }
                return;
            }
            
            String currentVersionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            String serverVersionStr = version.getVersion() != null ? version.getVersion() : "";
            String updateContent = version.getUpdateContent() != null ? version.getUpdateContent() : "";
            
            Toast.makeText(this, "当前版本: " + currentVersionName + ", 服务器版本: " + serverVersionStr, Toast.LENGTH_LONG).show();
            
            if (isNewerVersion(currentVersionName, serverVersionStr)) {
                if (tvUpdateStatus != null) {
                    tvUpdateStatus.setText("发现新版本");
                }
                if (tvUpdateInfo != null) {
                    tvUpdateInfo.setText("版本 " + serverVersionStr + sizeLine(version) + "\n" + updateContent);
                }
                if (btnDownload != null) {
                    btnDownload.setVisibility(View.VISIBLE);
                    btnDownload.setText("下载更新");
                }
                
                if (version.getForceUpdate() == 1) {
                    showForceUpdateDialog(version);
                }
            } else {
                if (tvUpdateStatus != null) {
                    tvUpdateStatus.setText("已是最新版本");
                }
                if (tvUpdateInfo != null) {
                    tvUpdateInfo.setText("当前版本已是最新");
                }
                if (btnDownload != null) {
                    btnDownload.setVisibility(View.GONE);
                }
            }
        } catch (Exception e) {
            if (tvUpdateStatus != null) {
                tvUpdateStatus.setText("检查失败");
            }
            if (tvUpdateInfo != null) {
                tvUpdateInfo.setText(e.getMessage() != null ? e.getMessage() : "未知错误");
            }
            e.printStackTrace();
        }
    }
    
    private boolean isNewerVersion(String currentVersion, String serverVersion) {
        try {
            String[] currentParts = currentVersion.split("\\.");
            String[] serverParts = serverVersion.split("\\.");
            
            int major1 = currentParts.length > 0 ? Integer.parseInt(currentParts[0]) : 0;
            int minor1 = currentParts.length > 1 ? Integer.parseInt(currentParts[1]) : 0;
            int patch1 = currentParts.length > 2 ? Integer.parseInt(currentParts[2]) : 0;
            
            int major2 = serverParts.length > 0 ? Integer.parseInt(serverParts[0]) : 0;
            int minor2 = serverParts.length > 1 ? Integer.parseInt(serverParts[1]) : 0;
            int patch2 = serverParts.length > 2 ? Integer.parseInt(serverParts[2]) : 0;
            
            if (major2 > major1) return true;
            if (major2 == major1 && minor2 > minor1) return true;
            if (major2 == major1 && minor2 == minor1 && patch2 > patch1) return true;
            
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
    
    private String sizeLine(AppVersion version) {
        long size = version != null ? version.getFileSize() : 0;
        if (size <= 0) {
            return "";
        }
        return String.format(java.util.Locale.CHINA, "\n安装包大小：%.2f MB", size / 1024.0 / 1024.0);
    }

    private void showForceUpdateDialog(AppVersion version) {
        new AlertDialog.Builder(this)
                .setTitle("发现新版本")
                .setMessage("版本 " + version.getVersion() + sizeLine(version) + "\n\n" + version.getUpdateContent())
                .setCancelable(false)
                .setPositiveButton("立即更新", (dialog, which) -> downloadUpdate())
                .show();
    }
    
    private void downloadUpdate() {
        if (latestVersion == null) {
            Toast.makeText(this, "请先检查更新", Toast.LENGTH_SHORT).show();
            return;
        }
        
        startDownload();
    }
    
    private void startDownload() {
        String downloadUrl = ApiConfig.BASE_URL + ApiConfig.API_DOWNLOAD_APP;
        if (latestVersion != null && latestVersion.getFilePath() != null && !latestVersion.getFilePath().isEmpty()) {
            String path = latestVersion.getFilePath();
            downloadUrl = path.startsWith("http") ? path : ApiConfig.BASE_URL + path;
        } else if (latestVersion != null && latestVersion.getId() > 0) {
            downloadUrl += "?id=" + latestVersion.getId();
        }
        android.util.Log.d("AboutActivity", "开始下载，URL: " + downloadUrl);
        
        // 使用应用内部目录，不请求外部存储权限
        File apkFile = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "zmvip_app_update.apk");
        if (apkFile.exists()) {
            apkFile.delete();
        }
        
        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(downloadUrl));
        request.setTitle("下载更新");
        request.setDescription("正在下载新版本...");
        
        // 使用setDestinationInExternalFilesDir而不是setDestinationUri，这个方法更稳定
        request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "zmvip_app_update.apk");
        
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setMimeType("application/vnd.android.package-archive");
        request.setAllowedOverMetered(true);
        request.setAllowedOverRoaming(true);
        
        try {
            downloadId = downloadManager.enqueue(request);
            btnDownload.setVisibility(View.GONE);
            progressBar.setVisibility(View.VISIBLE);
            tvDownloadProgress.setVisibility(View.VISIBLE);
            tvDownloadProgress.setText("下载中...");
            Toast.makeText(this, "开始下载", Toast.LENGTH_SHORT).show();
            
            // 启动进度监控
            monitorDownloadProgress();
        } catch (Exception e) {
            android.util.Log.e("AboutActivity", "下载失败", e);
            Toast.makeText(this, "下载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            btnDownload.setVisibility(View.VISIBLE);
        }
    }
    
    private void monitorDownloadProgress() {
        executor.execute(() -> {
            boolean downloading = true;
            while (downloading) {
                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadId);
                android.database.Cursor cursor = downloadManager.query(query);
                
                if (cursor != null && cursor.moveToFirst()) {
                    int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int status = cursor.getInt(statusIndex);
                    
                    if (status == DownloadManager.STATUS_SUCCESSFUL || 
                        status == DownloadManager.STATUS_FAILED) {
                        downloading = false;
                    } else if (status == DownloadManager.STATUS_RUNNING) {
                        int bytesDownloadedIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                        int bytesTotalIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                        long bytesDownloaded = cursor.getLong(bytesDownloadedIndex);
                        long bytesTotal = cursor.getLong(bytesTotalIndex);
                        
                        if (bytesTotal > 0) {
                            int progress = (int) ((bytesDownloaded * 100) / bytesTotal);
                            final String progressText = "下载中: " + progress + "%";
                            runOnUiThread(() -> {
                                if (tvDownloadProgress != null) {
                                    tvDownloadProgress.setText(progressText);
                                }
                            });
                        }
                    }
                }
                
                if (cursor != null) {
                    cursor.close();
                }
                
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    break;
                }
            }
        });
    }
    
    private void installApk(File apkFile) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!getPackageManager().canRequestPackageInstalls()) {
                    pendingApkFile = apkFile;
                    Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                    intent.setData(android.net.Uri.parse("package:" + getPackageName()));
                    installPermissionLauncher.launch(intent);
                    return;
                }
            }
            
            Intent intent = new Intent(Intent.ACTION_VIEW);
            Uri apkUri;
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                apkUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", apkFile);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                apkUri = Uri.fromFile(apkFile);
            }
            
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            
            // 记录APK文件路径，以便后续删除
            getSharedPreferences("app_update", MODE_PRIVATE)
                    .edit()
                    .putString("apk_path", apkFile.getAbsolutePath())
                    .apply();
                    
        } catch (Exception e) {
            android.util.Log.e("AboutActivity", "安装失败", e);
            Toast.makeText(this, "安装失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void deleteApkIfExists() {
        try {
            String apkPath = getSharedPreferences("app_update", MODE_PRIVATE)
                    .getString("apk_path", null);
            if (apkPath != null) {
                File apkFile = new File(apkPath);
                if (apkFile.exists()) {
                    boolean deleted = apkFile.delete();
                    android.util.Log.d("AboutActivity", "删除APK文件: " + apkPath + ", 结果: " + deleted);
                    if (deleted) {
                        getSharedPreferences("app_update", MODE_PRIVATE)
                                .edit()
                                .remove("apk_path")
                                .apply();
                    }
                }
            }
        } catch (Exception e) {
            android.util.Log.e("AboutActivity", "删除APK失败", e);
        }
    }
    
    private class DownloadCompleteReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            android.util.Log.d("AboutActivity", "下载完成，ID: " + id + ", 期望ID: " + downloadId);
            
            if (id == downloadId) {
                progressBar.setVisibility(View.GONE);
                tvDownloadProgress.setVisibility(View.GONE);
                
                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadId);
                android.database.Cursor cursor = downloadManager.query(query);
                
                if (cursor != null && cursor.moveToFirst()) {
                    int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int status = cursor.getInt(statusIndex);
                    
                    android.util.Log.d("AboutActivity", "下载状态: " + status);
                    
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        // 直接使用我们已知的文件路径
                        File apkFile = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "zmvip_app_update.apk");
                        
                        android.util.Log.d("AboutActivity", "APK文件: " + apkFile.getAbsolutePath() + ", 存在: " + apkFile.exists() + ", 大小: " + (apkFile.exists() ? apkFile.length() : 0));
                        
                        if (apkFile.exists() && apkFile.length() > 0) {
                            Toast.makeText(context, "下载完成，开始安装", Toast.LENGTH_SHORT).show();
                            installApk(apkFile);
                        } else {
                            Toast.makeText(context, "下载完成但文件不存在或为空", Toast.LENGTH_SHORT).show();
                            btnDownload.setVisibility(View.VISIBLE);
                        }
                    } else {
                        int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                        int reason = cursor.getInt(reasonIndex);
                        Toast.makeText(context, "下载失败，错误代码: " + reason, Toast.LENGTH_SHORT).show();
                        btnDownload.setVisibility(View.VISIBLE);
                    }
                }
                
                if (cursor != null) {
                    cursor.close();
                }
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (downloadReceiver != null) {
            try {
                unregisterReceiver(downloadReceiver);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (executor != null) {
            executor.shutdown();
        }
    }
}
