package com.kabirinvents.kabirlauncher

import android.app.UiAutomation
import android.view.accessibility.AccessibilityNodeInfo

/** Dismiss a system prompt from the emulator's background launcher only. */
internal fun UiAutomation.dismissPixelLauncherAnr() {
    val root = rootInActiveWindow ?: return
    if (root.findAccessibilityNodeInfosByText("Pixel Launcher").none {
            it.text?.toString()?.contains("isn't responding") == true
        }) return

    val wait = root.findAccessibilityNodeInfosByText("Wait").firstOrNull {
        it.text?.toString() == "Wait"
    } ?: return
    generateSequence(wait) { it.parent }
        .firstOrNull { it.isClickable }
        ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
}
