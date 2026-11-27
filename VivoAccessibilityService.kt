package com.shahid.vivo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class VivoAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { }
    override fun onInterrupt() { }

    fun readVisibleText(): String {
        val root = rootInActiveWindow ?: return ""
        val output = StringBuilder()
        collectText(root, output)
        root.recycle()
        return output.toString().take(5000)
    }

    private fun collectText(node: AccessibilityNodeInfo, out: StringBuilder) {
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.append(it).append('\n') }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.append(it).append('\n') }
        for (i in 0 until node.childCount) node.getChild(i)?.let { child ->
            collectText(child, out)
            child.recycle()
        }
    }

    fun clickVisibleText(target: String): Boolean {
        if (target.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(target)
        var clicked = false
        for (node in nodes) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) {
                    clicked = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    break
                }
                current = current.parent
            }
            if (clicked) break
        }
        root.recycle()
        return clicked
    }

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodes = ArrayList<AccessibilityNodeInfo>()
        collectScrollable(root, nodes)
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val result = nodes.firstOrNull { it.performAction(action) } != null
        nodes.forEach { it.recycle() }
        root.recycle()
        return result
    }

    private fun collectScrollable(node: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        if (node.isScrollable) out.add(AccessibilityNodeInfo.obtain(node))
        for (i in 0 until node.childCount) node.getChild(i)?.let { child ->
            collectScrollable(child, out)
            child.recycle()
        }
    }

    companion object {
        @Volatile var instance: VivoAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
