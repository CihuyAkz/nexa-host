package com.nexahost.app.runtime

import android.content.Context
import android.os.Build
import android.os.PowerManager

object CompatibilityChecker {
    fun summary(context: Context, runtime: JavaRuntime?): String {
        val target = context.applicationInfo.targetSdkVersion
        val execLine = when {
            Build.VERSION.SDK_INT < 29 -> "Running files from app storage: allowed on this Android version."
            target <= 28 -> "Running files from app storage: allowed for apps built with target SDK $target."
            else -> "Running files from app storage: probably blocked for apps built with target SDK $target on this Android version."
        }
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryLine = if (power?.isIgnoringBatteryOptimizations(context.packageName) == true) {
            "Battery optimization: exempt."
        } else {
            "Battery optimization: not exempt. Android may pause the server in the background."
        }
        val childLine = if (Build.VERSION.SDK_INT >= 31) {
            "Android 12 and newer can kill background child processes. If the server stops by itself, disable child process restrictions in Developer options (Android 14 and newer) or follow the adb steps in Compatibility info."
        } else {
            "Child process restrictions: not applied on this Android version."
        }
        val runtimeLine = if (runtime == null) {
            "Java runtime: none imported."
        } else {
            val probe = JavaRuntimeManager.probe(runtime.javaPath)
            probe.fold(
                { "Java runtime ${runtime.name}: runs (${it.take(80)})." },
                { "Java runtime ${runtime.name}: failed to run. ${it.message.orEmpty().take(200)}" }
            )
        }
        return listOf(
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "CPU: ${Build.SUPPORTED_ABIS.joinToString(", ")}",
            execLine,
            runtimeLine,
            batteryLine,
            childLine
        ).joinToString("\n\n")
    }
}
