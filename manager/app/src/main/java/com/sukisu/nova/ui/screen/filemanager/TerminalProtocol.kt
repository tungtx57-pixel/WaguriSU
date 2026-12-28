package com.sukisu.nova.ui.screen.filemanager

internal fun terminalCompletion(status: Int): String {
    val detail = when {
        status == Int.MIN_VALUE -> " (unknown status)"
        status < 0 -> " (signal ${-status})"
        status > 0 -> " (error $status)"
        else -> ""
    }
    return "[Process completed$detail - press Enter]"
}

// The parent survives Ctrl+C to collect the foreground command's exit status.
// The child restores normal INT handling before replacing itself with the program.
internal fun foregroundCommand(quotedDirectory: String, command: String): String = """
    cd $quotedDirectory || exit ${'$'}?
    trap '' INT
    (
        trap - INT
        $command
    )
    status=${'$'}?
    exit "${'$'}status"
""".trimIndent() + "\n"
