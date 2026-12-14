package dev.falsis.vessel.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo

/**
 * Lifecycle-tracked wrapper around Compose [FocusRequester].
 *
 * Compose's `focusProperties { left/right/up/down = requester }` throws an uncaught
 * `IllegalStateException: FocusRequester is not initialized` during D-Pad traversal if
 * the target node is not currently attached (e.g. recycled in a LazyColumn, hidden by
 * settings, or mid-transition).
 *
 * Returning [orDefault] inside `focusProperties` safely falls back to
 * [FocusRequester.Default] (standard 2D focus search) whenever no node is attached.
 */
@Stable
class SafeFocusRequester(
    val requester: FocusRequester = FocusRequester(),
) {
    private var attachedCount by mutableIntStateOf(0)

    val isAttached: Boolean
        get() = attachedCount > 0

    internal fun onNodeAttached() {
        attachedCount += 1
    }

    internal fun onNodeDetached() {
        if (attachedCount > 0) {
            attachedCount -= 1
        }
    }

    fun orDefault(): FocusRequester =
        if (isAttached) requester else FocusRequester.Default

    fun requestFocusSafely(): Boolean {
        if (!isAttached) return false
        return runCatching {
            requester.requestFocus()
            true
        }.getOrDefault(false)
    }
}

@Composable
fun rememberSafeFocusRequester(): SafeFocusRequester = remember { SafeFocusRequester() }

fun Modifier.safeFocusRequester(target: SafeFocusRequester): Modifier =
    this
        .then(SafeFocusAttachmentElement(target))
        .focusRequester(target.requester)

private class SafeFocusAttachmentNode(
    var target: SafeFocusRequester,
) : Modifier.Node() {
    override fun onAttach() {
        target.onNodeAttached()
    }

    override fun onDetach() {
        target.onNodeDetached()
    }

    fun updateTarget(newTarget: SafeFocusRequester) {
        if (newTarget === target) return
        if (isAttached) {
            target.onNodeDetached()
            target = newTarget
            target.onNodeAttached()
        } else {
            target = newTarget
        }
    }
}

private data class SafeFocusAttachmentElement(
    val target: SafeFocusRequester,
) : ModifierNodeElement<SafeFocusAttachmentNode>() {
    override fun create(): SafeFocusAttachmentNode = SafeFocusAttachmentNode(target)

    override fun update(node: SafeFocusAttachmentNode) {
        node.updateTarget(target)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "safeFocusRequester"
    }
}
