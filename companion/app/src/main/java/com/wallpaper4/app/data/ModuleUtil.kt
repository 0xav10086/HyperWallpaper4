package com.wallpaper4.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object ModuleUtil {
    const val MODULE_PACKAGE = "com.wallpaper4.module"
    const val VECTOR_PACKAGE = "org.matrix.vector.manager"

    fun isInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    fun openPackage(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
        val details = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(details)
            true
        }.getOrDefault(false)
    }
}
