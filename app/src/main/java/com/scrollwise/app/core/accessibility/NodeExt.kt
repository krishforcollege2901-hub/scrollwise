package com.scrollwise.app.core.accessibility

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

@Suppress("DEPRECATION")
fun AccessibilityNodeInfo.safeRecycle() {
    // recycle() is a no-op from API 33; before that nodes are pooled and must be recycled.
    if (Build.VERSION.SDK_INT < 33) {
        try {
            recycle()
        } catch (_: Throwable) {
        }
    }
}

private fun AccessibilityNodeInfo.findById(id: String): List<AccessibilityNodeInfo> =
    findAccessibilityNodeInfosByViewId(id) ?: emptyList()

/** True when at least one node with this view id is visible to the user. */
fun AccessibilityNodeInfo.hasVisible(id: String): Boolean {
    val nodes = findById(id)
    try {
        return nodes.any { it.isVisibleToUser }
    } finally {
        nodes.forEach { it.safeRecycle() }
    }
}

/** Runs [block] on the first visible node with this view id and recycles all matches afterwards. */
inline fun <R> AccessibilityNodeInfo.withFirstVisible(id: String, block: (AccessibilityNodeInfo) -> R): R? {
    val nodes = findAccessibilityNodeInfosByViewId(id) ?: return null
    try {
        val first = nodes.firstOrNull { it.isVisibleToUser } ?: return null
        return block(first)
    } finally {
        nodes.forEach { it.safeRecycle() }
    }
}

/**
 * Breadth-first walk over at most [maxNodes] nodes (including this one). [visit] receives each
 * node and returns true to stop early. Nodes are recycled as soon as they are no longer needed.
 */
fun AccessibilityNodeInfo.walk(maxNodes: Int, visit: (AccessibilityNodeInfo) -> Boolean) {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.addLast(this)
    var visited = 0
    try {
        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            val stop = visit(node)
            if (!stop) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.addLast(it) }
                }
            }
            if (node !== this) node.safeRecycle()
            if (stop) break
        }
    } finally {
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            if (n !== this) n.safeRecycle()
        }
    }
}
