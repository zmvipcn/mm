package cn.zmvip.mm

import android.content.Context
import android.content.Intent

object AppBadge {
    fun update(context: Context, count: Int) {
        val n = count.coerceAtLeast(0)
        val pkg = context.packageName
        val cls = MainActivity::class.java.name
        runCatching {
            val intent = Intent("android.intent.action.BADGE_COUNT_UPDATE").apply {
                putExtra("badge_count", n)
                putExtra("badge_count_package_name", pkg)
                putExtra("badge_count_class_name", cls)
            }
            context.sendBroadcast(intent)
        }
        runCatching {
            val intent = Intent("com.huawei.android.launcher.action.CHANGE_BADGE").apply {
                putExtra("package", pkg)
                putExtra("class", cls)
                putExtra("badge_count", n)
            }
            context.sendBroadcast(intent)
        }
    }
}
