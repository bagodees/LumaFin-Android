package io.github.bagodees.lumafin.mobile.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * For a screen drawn over the app (the PIN pad, "Make it yours", the tour): taps anywhere on it stay on
 * it, instead of reaching the tabs and pages hidden underneath.
 */
fun Modifier.coversBelow(): Modifier = pointerInput(Unit) {
	awaitPointerEventScope {
		while (true) awaitPointerEvent().changes.forEach { it.consume() }
	}
}
