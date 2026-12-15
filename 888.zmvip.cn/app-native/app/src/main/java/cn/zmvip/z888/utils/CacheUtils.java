package cn.zmvip.z888.utils;

import android.content.Context;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.math.BigDecimal;

import cn.zmvip.z888.ZMVIPApplication;

public class CacheUtils {
    
    public static String getTotalCacheSize() {
        long cacheSize = 0;
        
        cacheSize += getFolderSize(ZMVIPApplication.getContext().getCacheDir());
        
        if (Environment.getExternalStorageState().equals(Environment.MEDIA_MOUNTED)) {
            cacheSize += getFolderSize(ZMVIPApplication.getContext().getExternalCacheDir());
        }
        
        return getFormatSize(cacheSize);
    }
    
    public static void clearAllCache() {
        try {
            cn.zmvip.z888.api.ApiClient.clearHttpCache();
        } catch (Exception e) {
            e.printStackTrace();
        }
        deleteDirExcept(ZMVIPApplication.getContext().getCacheDir(), "http_cache");
        
        if (Environment.getExternalStorageState().equals(Environment.MEDIA_MOUNTED)) {
            deleteDir(ZMVIPApplication.getContext().getExternalCacheDir());
        }
    }
    
    private static boolean deleteDirExcept(File dir, String keepName) {
        if (dir == null || !dir.isDirectory()) {
            return false;
        }
        String[] children = dir.list();
        if (children != null) {
            for (String child : children) {
                if (keepName != null && keepName.equals(child)) {
                    continue;
                }
                deleteDir(new File(dir, child));
            }
        }
        return true;
    }
    
    private static boolean deleteDir(File dir) {
        if (dir != null && dir.isDirectory()) {
            String[] children = dir.list();
            if (children != null) {
                for (String child : children) {
                    boolean success = deleteDir(new File(dir, child));
                    if (!success) {
                        return false;
                    }
                }
            }
            return dir.delete();
        }
        return false;
    }
    
    private static long getFolderSize(File file) {
        long size = 0;
        try {
            File[] fileList = file.listFiles();
            if (fileList != null) {
                for (File f : fileList) {
                    if (f.isDirectory()) {
                        size += getFolderSize(f);
                    } else {
                        size += f.length();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return size;
    }
    
    private static String getFormatSize(double size) {
        double kiloByte = size / 1024;
        if (kiloByte < 1) {
            return size + "B";
        }
        
        double megaByte = kiloByte / 1024;
        if (megaByte < 1) {
            BigDecimal result1 = new BigDecimal(Double.toString(kiloByte));
            return result1.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString() + "KB";
        }
        
        double gigaByte = megaByte / 1024;
        if (gigaByte < 1) {
            BigDecimal result2 = new BigDecimal(Double.toString(megaByte));
            return result2.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString() + "MB";
        }
        
        double teraBytes = gigaByte / 1024;
        if (teraBytes < 1) {
            BigDecimal result3 = new BigDecimal(Double.toString(gigaByte));
            return result3.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString() + "GB";
        }
        
        BigDecimal result4 = new BigDecimal(teraBytes);
        return result4.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString() + "TB";
    }
}
