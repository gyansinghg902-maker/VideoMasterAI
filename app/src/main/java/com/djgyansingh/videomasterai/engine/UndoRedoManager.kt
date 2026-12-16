package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.TimelineState

class UndoRedoManager(
    maxHistorySize: Int = 50
) {
    private val historyLimit: Int = maxHistorySize.coerceAtLeast(1)
    private val undoStack = ArrayDeque<TimelineState>()
    private val redoStack = ArrayDeque<TimelineState>()

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun recordState(currentState: TimelineState) {
        if (undoStack.lastOrNull() == currentState) return
        undoStack.addLast(currentState)
        while (undoStack.size > historyLimit) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun undo(currentState: TimelineState): TimelineState? {
        if (undoStack.isEmpty()) return null
        val previous = undoStack.removeLast()
        redoStack.addLast(currentState)
        while (redoStack.size > historyLimit) {
            redoStack.removeFirst()
        }
        return previous
    }

    fun redo(currentState: TimelineState): TimelineState? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(currentState)
        while (undoStack.size > historyLimit) {
            undoStack.removeFirst()
        }
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
