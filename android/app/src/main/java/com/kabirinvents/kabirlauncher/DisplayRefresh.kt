package com.kabirinvents.kabirlauncher

import android.app.Activity
import android.view.Display

/** Prefer faster modes without changing the display's current resolution. */
internal fun Display.maximumRefreshRate():Float {
    val current=mode
    return supportedModes.filter{it.physicalWidth==current.physicalWidth && it.physicalHeight==current.physicalHeight}
        .maxOfOrNull{it.refreshRate} ?: refreshRate
}

@Suppress("DEPRECATION")
internal fun Activity.requestSmoothDisplay() {
    val rate=windowManager.defaultDisplay.maximumRefreshRate()
    if(window.attributes.preferredRefreshRate!=rate) {
        window.attributes=window.attributes.apply{preferredRefreshRate=rate}
    }
}
