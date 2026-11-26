package com.wiffles.edupage.ui.core.sheets

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.wiffles.edupage.ui.modifiers.SheetBlurGate
import com.wiffles.edupage.ui.theme.ExpressiveSheetShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = ExpressiveSheetShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier.statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            SheetWindowBlur()
            content()
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

/**
 * Applies the platform's "blur behind" to the sheet's own dialog window, which is the only way
 * to truly frost the app behind a modal sheet (the sheet renders in a separate window). Silently
 * does nothing below Android 12 or when the user turns bottom-sheet blur off.
 */
@Composable
private fun SheetWindowBlur() {
    val view = LocalView.current
    val density = LocalDensity.current
    val radiusPx = with(density) { SheetBlurGate.radiusDp.dp.roundToPx() }
    DisposableEffect(view, SheetBlurGate.enabled) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !SheetBlurGate.enabled) {
            onDispose { }
        } else {
            val window = (view.parent as? DialogWindowProvider)?.window
            runCatching {
                window?.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window?.setBackgroundBlurRadius(radiusPx)
            }
            onDispose {
                runCatching {
                    window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window?.setBackgroundBlurRadius(0)
                }
            }
        }
    }
}

