package cn.zmvip.mm

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle

object AppBadge {
    fun update(context: Context, count: Int) {
        val n = count.coerceAtLeast(0)
        val pkg = context.packageName
        val cls = MainActivity::class.java.name
        runCatching {
            context.sendBroadcast(
                Intent("android.intent.action.BADGE_COUNT_UPDATE").apply {
                    putExtra("badge_count", n)
                    putExtra("badge_count_package_name", pkg)
                    putExtra("badge_count_class_name", cls)
                }
            )
        }
        runCatching {
            context.sendBroadcast(
                Intent("com.huawei.android.launcher.action.CHANGE_BADGE").apply {
                    putExtra("package", pkg)
                    putExtra("class", cls)
                    putExtra("badgeNumber", n)
                    putExtra("badgenumber", n)
                    putExtra("badge_count", n)
                    putExtra("badge_count_package_name", pkg)
                    putExtra("badge_count_class_name", cls)
                }
            )
        }
        huaweiBadgeProvider(context, pkg, cls, n)
    }

    private fun huaweiBadgeProvider(context: Context, pkg: String, cls: String, count: Int) {
        val extras = Bundle().apply {
            putString("package", pkg)
            putString("class", cls)
            putInt("badgenumber", count)
            putInt("badgeNumber", count)
            putInt("badge_count", count)
            putString("badge_count_package_name", pkg)
            putString("badge_count_class_name", cls)
        }
        listOf(
            "content://com.huawei.android.launcher.settings/badge/",
            "content://com.hihonor.android.launcher.settings/badge/"
        ).forEach { uri ->
            runCatching {
                context.contentResolver.call(Uri.parse(uri), "change_badge", null, extras)
            }
        }
    }
}
