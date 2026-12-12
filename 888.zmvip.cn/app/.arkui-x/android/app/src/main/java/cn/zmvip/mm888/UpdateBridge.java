package cn.zmvip.mm888;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

import ohos.ace.adapter.capability.bridge.BridgePlugin;

public class UpdateBridge extends BridgePlugin {
    private final Context appContext;

    public UpdateBridge(Activity activity, String bridgeName, int instanceId) {
        super(activity, bridgeName, instanceId);
        this.appContext = activity.getApplicationContext();
    }

    public String readClipboard() {
        try {
            ClipboardManager manager = (ClipboardManager) appContext.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null || !manager.hasPrimaryClip()) {
                return "";
            }
            ClipData clip = manager.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) {
                return "";
            }
            CharSequence text = clip.getItemAt(0).coerceToText(appContext);
            return text == null ? "" : text.toString();
        } catch (Exception err) {
            return "";
        }
    }

    public String startUpdate(String url, String version, String size, String sha256) {
        if (url == null || url.isEmpty()) {
            return "err:empty url";
        }
        try {
            JSONObject params = new JSONObject();
            params.put("url", url);
            params.put("version", version == null ? "" : version);
            params.put("size", size == null ? "0" : size);
            params.put("sha256", sha256 == null ? "" : sha256);
            Intent intent = new Intent(appContext, UpdateActivity.class);
            intent.putExtra("params", params.toString());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            appContext.startActivity(intent);
            return "ok";
        } catch (Exception err) {
            return "err:" + err.getMessage();
        }
    }
}
