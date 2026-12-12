package cn.zmvip.mm888;

import android.os.Bundle;
import android.util.Log;

import ohos.stage.ability.adapter.StageActivity;


/**
 * Example ace activity class, which will load ArkUI-X ability instance.
 * StageActivity is provided by ArkUI-X
 *
 * @since 2025-01-15
 */
public class EntryEntryAbilityActivity extends StageActivity {
    private UpdateBridge updateBridge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Log.e("Hi888", "EntryEntryAbilityActivity");

        setInstanceName("cn.zmvip.mm888:entry:EntryAbility:");
        super.onCreate(savedInstanceState);
        updateBridge = new UpdateBridge(this, "mmUpdateBridge", getInstanceId());
    }
}
