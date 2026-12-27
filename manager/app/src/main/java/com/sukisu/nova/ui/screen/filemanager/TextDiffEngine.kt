package com.sukisu.nova.ui.screen.filemanager

internal object TextDiffEngine {

    private const val MAX_LCS_LINES = 1500

    fun computeDiff(leftText: String, rightText: String): Triple<List<DiffLine>, Int, Int> {
        val leftLines = leftText.replace("\r\n", "\n").split('\n')
        val rightLines = rightText.replace("\r\n", "\n").split('\n')

        val raw = if (leftLines.size <= MAX_LCS_LINES && rightLines.size <= MAX_LCS_LINES) {
            lcsDiff(leftLines, rightLines)
        } else {
            positionalDiff(leftLines, rightLines)
        }

        var added = 0
        var removed = 0
        for (line in raw) {
            when (line.kind) {
                DiffLineKind.ADDED -> added++
                DiffLineKind.REMOVED -> removed++
                DiffLineKind.EQUAL -> Unit
            }
        }
        return Triple(raw, added, removed)
    }

    private fun lcsDiff(a: List<String>, b: List<String>): List<DiffLine> {
        val n = a.size
        val m = b.size
        val dp = Array(n + 1) { IntArray(m + 1) }

        for (i in n - 1 downTo 0) {
            val ai = a[i]
            val row = dp[i]
            val next = dp[i + 1]
            for (j in m - 1 downTo 0) {
                row[j] = if (ai == b[j]) {
                    next[j + 1] + 1
                } else {
                    maxOf(next[j], row[j + 1])
                }
            }
        }

        val out = ArrayList<DiffLine>(n + m)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            if (a[i] == b[j]) {
                out += DiffLine(DiffLineKind.EQUAL, i + 1, j + 1, a[i])
                i++
                j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                out += DiffLine(DiffLineKind.REMOVED, i + 1, null, a[i])
                i++
            } else {
                out += DiffLine(DiffLineKind.ADDED, null, j + 1, b[j])
                j++
            }
        }
        while (i < n) {
            out += DiffLine(DiffLineKind.REMOVED, i + 1, null, a[i])
            i++
        }
        while (j < m) {
            out += DiffLine(DiffLineKind.ADDED, null, j + 1, b[j])
            j++
        }
        return out
    }

    private fun positionalDiff(a: List<String>, b: List<String>): List<DiffLine> {
        val maxLen = maxOf(a.size, b.size)
        val out = ArrayList<DiffLine>(maxLen)
        for (i in 0 until maxLen) {
            val l = a.getOrNull(i)
            val r = b.getOrNull(i)
            when {
                l == r && l != null -> out += DiffLine(DiffLineKind.EQUAL, i + 1, i + 1, l)
                else -> {
                    if (l != null) out += DiffLine(DiffLineKind.REMOVED, i + 1, null, l)
                    if (r != null) out += DiffLine(DiffLineKind.ADDED, null, i + 1, r)
                }
            }
        }
        return out
    }
}
