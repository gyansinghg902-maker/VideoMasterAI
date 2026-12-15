
package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.TimelineClip
import com.djgyansingh.videomasterai.ui.ColorAdjustState

data class EditorSnapshot(
    val clips: List<TimelineClip>,
    val colorAdjust: ColorAdjustState,
    val overlayText: String,
    val textPosX: Float,
    val textPosY: Float
)

class EditorHistoryManager(initialSnapshot: EditorSnapshot) {
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    var current: EditorSnapshot = initialSnapshot
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun recordState(newSnapshot: EditorSnapshot) {
        if (newSnapshot == current) return
        undoStack.addLast(current)
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
        current = newSnapshot
    }

    fun undo(): EditorSnapshot? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    fun redo(): EditorSnapshot? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }

    fun reset(newInitial: EditorSnapshot) {
        undoStack.clear()
        redoStack.clear()
        current = newInitial
    }
}
