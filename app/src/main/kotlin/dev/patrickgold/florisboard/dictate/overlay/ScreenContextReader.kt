/*
 * Copyright (C) 2026 Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import dev.patrickgold.florisboard.dictate.arianne.ScreenCaptureResult
import dev.patrickgold.florisboard.dictate.arianne.ScreenContextClassifier
import dev.patrickgold.florisboard.dictate.arianne.ScreenNode

/**
 * Strictly on-demand reader of visible text in the active app window underneath Arianne's pill.
 *
 * Never subscribes to `typeWindowContentChanged` and never logs screen text. Only called when
 * the user explicitly opens the pill menu or triggers Draft Reply / Live Prompt.
 */
internal object ScreenContextReader {

    private const val MAX_DEPTH = 24

    fun capture(service: AccessibilityService): ScreenCaptureResult {
        val ownPkg = service.packageName
        val root = findTargetAppRoot(service, ownPkg) ?: return ScreenCaptureResult.Empty
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == ownPkg || ScreenContextClassifier.isOwnOrSystemPackage(pkg)) {
            return ScreenCaptureResult.Empty
        }
        if (ScreenContextClassifier.isSensitivePackage(pkg)) {
            return ScreenCaptureResult.Blocked(pkg)
        }

        val dm = service.resources.displayMetrics
        val nodes = collectVisibleNodes(root)
        val appLabel = resolveAppLabel(service, pkg)
        return ScreenContextClassifier.extract(
            packageName = pkg,
            appName = appLabel,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
            nodes = nodes,
            capturedAtMs = System.currentTimeMillis(),
        )
    }

    /**
     * Picks the topmost `TYPE_APPLICATION` window whose root is not Arianne itself or SystemUI,
     * falling back to `rootInActiveWindow` when the window list is empty.
     */
    private fun findTargetAppRoot(
        service: AccessibilityService,
        ownPkg: String,
    ): AccessibilityNodeInfo? {
        val appWindows = runCatching { service.windows }.getOrNull()
            .orEmpty()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { it.layer }

        for (window in appWindows) {
            val root = runCatching { window.root }.getOrNull() ?: continue
            val pkg = root.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg != ownPkg && !ScreenContextClassifier.isOwnOrSystemPackage(pkg)) {
                return root
            }
        }

        val activeRoot = runCatching { service.rootInActiveWindow }.getOrNull() ?: return null
        val activePkg = activeRoot.packageName?.toString().orEmpty()
        return if (activePkg.isNotBlank() && activePkg != ownPkg && !ScreenContextClassifier.isOwnOrSystemPackage(activePkg)) {
            activeRoot
        } else {
            null
        }
    }

    private fun collectVisibleNodes(root: AccessibilityNodeInfo): List<ScreenNode> {
        val result = ArrayList<ScreenNode>(64)
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < ScreenContextClassifier.MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++

            val isPassword = runCatching { node.isPassword }.getOrDefault(false)
            val isVisible = runCatching { node.isVisibleToUser }.getOrDefault(true)
            if (isPassword || !isVisible) continue

            val text = extractNodeText(node)
            if (text.isNotEmpty()) {
                rect.setEmpty()
                runCatching { node.getBoundsInScreen(rect) }
                result.add(
                    ScreenNode(
                        text = text,
                        left = rect.left,
                        top = rect.top,
                        right = rect.right,
                        bottom = rect.bottom,
                        isEditable = runCatching { node.isEditable }.getOrDefault(false),
                        isFocused = runCatching { node.isFocused }.getOrDefault(false),
                        isClickable = runCatching { node.isClickable }.getOrDefault(false),
                        isPassword = false,
                        isVisibleToUser = true,
                        className = runCatching { node.className?.toString() }.getOrNull(),
                        viewIdResourceName = runCatching { node.viewIdResourceName }.getOrNull(),
                    ),
                )
            }

            if (depth >= MAX_DEPTH) continue
            val childCount = runCatching { node.childCount }.getOrDefault(0)
            for (i in 0 until childCount) {
                if (visited + queue.size >= ScreenContextClassifier.MAX_NODES * 2) break
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                queue.addLast(child to (depth + 1))
            }
        }
        return result
    }

    private fun extractNodeText(node: AccessibilityNodeInfo): String {
        val rawText = runCatching { node.text?.toString() }.getOrNull()?.trim().orEmpty()
        if (rawText.isNotEmpty()) return rawText
        // Avoid reading contentDescription on editable fields (often placeholders/labels).
        if (runCatching { node.isEditable }.getOrDefault(false)) return ""
        val desc = runCatching { node.contentDescription?.toString() }.getOrNull()?.trim().orEmpty()
        // Only use contentDescription if it looks like real multi-word content, not an icon label.
        return if (desc.length >= 12 && desc.contains(' ')) desc else ""
    }

    private fun resolveAppLabel(service: AccessibilityService, packageName: String): String {
        val label = runCatching {
            val pm = service.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info)?.toString()
        }.getOrNull()
        return ScreenContextClassifier.friendlyAppName(packageName, label)
    }
}
