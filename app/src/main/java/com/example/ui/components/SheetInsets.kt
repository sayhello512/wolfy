package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Returns the bottom system navigation bar inset for ModalBottomSheet content.
 *
 * Inside a Dialog window on Android 9 (API 28) OEM ROMs (such as MIUI 3-button nav),
 * Compose's dialog-scoped WindowInsets.navigationBars can report 0.dp even when the
 * sheet draws behind the system Back/Home/Recents bar. We fall back to the host
 * Activity's root window insets and, if still 0 on API < 30 without hardware keys,
 * the system navigation_bar_height dimen so controls are never clipped.
 */
@Composable
fun rememberSheetBottomPadding(extraBottom: Dp = 12.dp): Dp {
    val context = LocalContext.current
    val density = LocalDensity.current
    val dialogNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val fallbackBottom = remember(context, density) {
        val activity = context.findActivity()
        val rootNavPx = activity?.window?.decorView?.let { decor ->
            ViewCompat.getRootWindowInsets(decor)
                ?.getInsets(WindowInsetsCompat.Type.navigationBars())
                ?.bottom
        } ?: 0
        when {
            rootNavPx > 0 -> with(density) { rootNavPx.toDp() }
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
                !ViewConfiguration.get(context).hasPermanentMenuKey() -> {
                val resId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
                if (resId > 0) with(density) { context.resources.getDimensionPixelSize(resId).toDp() }
                else 48.dp
            }
            else -> 0.dp
        }
    }

    return maxOf(dialogNavBottom, fallbackBottom) + extraBottom
}
