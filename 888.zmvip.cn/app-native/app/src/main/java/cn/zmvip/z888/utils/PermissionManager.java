package cn.zmvip.z888.utils;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class PermissionManager {

    public interface PermissionCallback {
        void onAllGranted();
        void onPermissionsDenied(List<String> deniedPermissions);
    }

    public static String[] getRequiredPermissions() {
        List<String> permissions = new ArrayList<>();
        
        permissions.add(Manifest.permission.CAMERA);
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.READ_MEDIA_IMAGES);
            permissions.add(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        
        permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
        permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        
        return permissions.toArray(new String[0]);
    }

    public static boolean hasAllPermissions(Context context) {
        for (String permission : getRequiredPermissions()) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    public static List<String> getDeniedPermissions(Context context) {
        List<String> denied = new ArrayList<>();
        for (String permission : getRequiredPermissions()) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                denied.add(permission);
            }
        }
        return denied;
    }

    public static void requestPermissions(AppCompatActivity activity, PermissionCallback callback) {
        List<String> denied = getDeniedPermissions(activity);
        
        if (denied.isEmpty()) {
            callback.onAllGranted();
            return;
        }

        ActivityResultLauncher<String[]> launcher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    List<String> stillDenied = new ArrayList<>();
                    for (String perm : denied) {
                        Boolean granted = result.get(perm);
                        if (granted == null || !granted) {
                            stillDenied.add(perm);
                        }
                    }
                    
                    if (stillDenied.isEmpty()) {
                        callback.onAllGranted();
                    } else {
                        callback.onPermissionsDenied(stillDenied);
                    }
                }
        );
        
        launcher.launch(denied.toArray(new String[0]));
    }
}
