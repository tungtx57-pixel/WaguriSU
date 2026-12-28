package com.sukisu.nova.ui.screen.filemanager

import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

enum class PaneSide {
    LEFT,
    RIGHT,
}

enum class SortMode {
    NAME,
    SIZE,
    DATE,
    TYPE,
}

enum class FileCategory {
    DIRECTORY,
    SYMLINK,
    APK,
    ARCHIVE,
    IMAGE,
    SCRIPT,
    CODE,
    TEXT,
    AUDIO_VIDEO,
    BINARY,
}

enum class CompressFormat(val ext: String, val label: String) {
    ZIP("zip", "ZIP"),
    TAR("tar", "TAR"),
    TAR_GZ("tar.gz", "TAR.GZ"),
}

enum class NewItemKind {
    FOLDER,
    FILE,
    SYMLINK,
}

@Immutable
data class FileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val isSymlink: Boolean = false,
    val symlinkTarget: String? = null,
    val size: Long = 0L,
    val lastModified: Long = 0L,
    val permissions: String = "---------",
    val octalMode: String = "0000",
    val uid: Int = 0,
    val gid: Int = 0,
    val isArchiveEntry: Boolean = false,
    val archiveEntryPath: String? = null,
    val compressedSize: Long = 0L,
)

@Immutable
data class ArchiveSession(
    val archivePath: String,
    val stagedFilePath: String,
    val isRootSource: Boolean,
    val innerDir: String = "",
    val isModifiableZip: Boolean = false,
    val isKsuModule: Boolean = false,
)

@Immutable
data class PaneState(
    val side: PaneSide,
    val currentPath: String,
    val entries: List<FileEntry> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedPaths: Set<String> = emptySet(),
    val sortMode: SortMode = SortMode.NAME,
    val sortAscending: Boolean = true,
    val showHidden: Boolean = true,
    val filterQuery: String = "",
    val backStack: List<String> = emptyList(),
    val forwardStack: List<String> = emptyList(),
    val archive: ArchiveSession? = null,
    val initialSide: PaneSide = side,
)

@Immutable
data class BookmarkItem(
    val label: String,
    val path: String,
    val isCustom: Boolean = false,
)

@Immutable
data class FilePropertiesInfo(
    val entry: FileEntry,
    val selinuxContext: String = "",
    val folderSummary: String? = null,
    val md5: String? = null,
    val sha1: String? = null,
    val sha256: String? = null,
    val crc32: String? = null,
    val isCalculatingHashes: Boolean = false,
)

@Immutable
data class ApkInspectInfo(
    val filePath: String,
    val stagedPath: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileSize: Long,
    val abis: List<String>,
    val dexCount: Int,
    val permissions: List<String>,
    val activityCount: Int,
    val serviceCount: Int,
    val receiverCount: Int,
    val providerCount: Int,
    val certSubject: String,
    val certSha256: String,
    val certSha1: String,
    val certMd5: String,
)

@Immutable
data class StorageSpaceInfo(
    val path: String,
    val totalBytes: Long,
    val availableBytes: Long,
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class TerminalPreferences(
    val fontSizeSp: Float = 12f,
    val boldFont: Boolean = false,
    val keepBlackTheme: Boolean = true,
    val doubleConfirmExit: Boolean = true,
)

@Immutable
data class InstalledAppEntry(
    val appName: String,
    val packageName: String,
    val apkPath: String,
    val apkSize: Long,
    val isSystem: Boolean,
    val versionName: String = "",
    val versionCode: Long = 0L,
    val splitSize: Long = 0L,
    val targetSdk: Int = 0,
    val minSdk: Int = 0,
    val dataDir1: String = "",
    val dataDir2: String = "",
    val obbDir: String = "",
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L,
    val uid: Int = 0,
    val applicationInfo: ApplicationInfo? = null,
)

@Immutable
data class SearchResultEntry(
    val name: String,
    val path: String,
    val parentDir: String,
    val isDirectory: Boolean,
    val matchSnippet: String? = null,
)

@Immutable
data class TextEditorState(
    val title: String,
    val sourcePath: String,
    val isRoot: Boolean,
    val archivePath: String? = null,
    val archiveEntryPath: String? = null,
    val archiveStagedPath: String? = null,
    val content: String,
    val originalContent: String,
    val encoding: String = "UTF-8",
    val readOnly: Boolean = false,
    val isAxmlDecoded: Boolean = false,
    val isSaving: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
) {
    val isDirty: Boolean get() = !readOnly && content != originalContent
}

@Immutable
data class HexViewerState(
    val title: String,
    val sourcePath: String,
    val isRoot: Boolean,
    val totalSize: Long,
    val pageOffset: Long = 0L,
    val pageSize: Int = 4096,
    val bytes: ByteArray = ByteArray(0),
    val isLoading: Boolean = false,
    val highlightOffset: Long? = null,
    val isArchiveReadOnly: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HexViewerState) return false
        return title == other.title &&
            sourcePath == other.sourcePath &&
            isRoot == other.isRoot &&
            totalSize == other.totalSize &&
            pageOffset == other.pageOffset &&
            pageSize == other.pageSize &&
            bytes.contentEquals(other.bytes) &&
            isLoading == other.isLoading &&
            highlightOffset == other.highlightOffset &&
            isArchiveReadOnly == other.isArchiveReadOnly
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + sourcePath.hashCode()
        result = 31 * result + isRoot.hashCode()
        result = 31 * result + totalSize.hashCode()
        result = 31 * result + pageOffset.hashCode()
        result = 31 * result + pageSize
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + isLoading.hashCode()
        result = 31 * result + (highlightOffset?.hashCode() ?: 0)
        result = 31 * result + isArchiveReadOnly.hashCode()
        return result
    }
}

enum class DiffLineKind {
    EQUAL,
    ADDED,
    REMOVED,
}

@Immutable
data class DiffLine(
    val kind: DiffLineKind,
    val leftLineNum: Int?,
    val rightLineNum: Int?,
    val text: String,
)

@Immutable
data class DiffViewerState(
    val leftTitle: String,
    val rightTitle: String,
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
)

@Immutable
data class ImageViewerState(
    val title: String,
    val displayFilePath: String,
    val sizeBytes: Long,
)

enum class ScriptEnvMode {
    SYSTEM,
    EXTENSION_PACK,
}

enum class RcRunMode {
    AUTO,
    SHELL,
    INIT_RC,
}

enum class ScriptOutputKind {
    STDOUT,
    STDERR,
    INPUT,
    SYSTEM,
}

@Immutable
data class ScriptOutputLine(
    val id: Long,
    val text: String,
    val kind: ScriptOutputKind,
)

@Immutable
data class ScriptRunnerState(
    val title: String,
    val scriptPath: String,
    val workingDir: String,
    val envMode: ScriptEnvMode,
    val asRoot: Boolean,
    val rcMode: RcRunMode = RcRunMode.AUTO,
    val resolvedModeLabel: String = "",
    val isInteractiveShell: Boolean = false,
    val pinned: Boolean = false,
    val isPty: Boolean = false,
    val terminalRows: List<androidx.compose.ui.text.AnnotatedString> = emptyList(),
    val scrollbackCount: Int = 0,
    val snapshotVersion: Long = 0L,
    val lines: List<ScriptOutputLine> = emptyList(),
    val partialLine: String = "",
    val isRunning: Boolean = true,
    val exitCode: Int? = null,
    val wasStopped: Boolean = false,
    val showPreferences: Boolean = false,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null,
)

sealed interface FileManagerDialog {
    data class ItemMenu(val entry: FileEntry) : FileManagerDialog
    data class Rename(val entry: FileEntry) : FileManagerDialog
    data class BatchRename(val entries: List<FileEntry>) : FileManagerDialog
    data class NewItem(val kind: NewItemKind) : FileManagerDialog
    data class DeleteConfirm(val entries: List<FileEntry>) : FileManagerDialog
    data class CopyMoveConfirm(
        val entries: List<FileEntry>,
        val destDir: String,
        val isMove: Boolean,
    ) : FileManagerDialog
    data class JumpToPath(val initialPath: String) : FileManagerDialog
    data class Permissions(val entries: List<FileEntry>, val selinuxContext: String = "") : FileManagerDialog
    data class Properties(val info: FilePropertiesInfo) : FileManagerDialog
    data class Compress(val entries: List<FileEntry>, val defaultName: String) : FileManagerDialog
    data class Search(
        val results: List<SearchResultEntry> = emptyList(),
        val isRunning: Boolean = false,
        val hasSearched: Boolean = false,
    ) : FileManagerDialog
    data object Bookmarks : FileManagerDialog
    data class AppExtractor(
        val apps: List<InstalledAppEntry> = emptyList(),
        val isLoading: Boolean = true,
        val includeSystem: Boolean = false,
    ) : FileManagerDialog
    data class InstalledAppDetail(val app: InstalledAppEntry) : FileManagerDialog
    data class ApkInspector(
        val info: ApkInspectInfo?,
        val isLoading: Boolean = true,
        val isInstalling: Boolean = false,
        val error: String? = null,
    ) : FileManagerDialog
    data class OpenAs(val entry: FileEntry, val isKsuModuleZip: Boolean = false) : FileManagerDialog
    data class ScriptAction(
        val entry: FileEntry,
        val envMode: ScriptEnvMode,
        val executeAsRoot: Boolean,
        val rcMode: RcRunMode = RcRunMode.AUTO,
        val showPreferences: Boolean = false,
    ) : FileManagerDialog
    data object SortOptions : FileManagerDialog
}

@Immutable
data class FileManagerUiState(
    val leftPane: PaneState = PaneState(side = PaneSide.LEFT, currentPath = "/sdcard"),
    val rightPane: PaneState = PaneState(side = PaneSide.RIGHT, currentPath = "/sdcard/Download"),
    val activePane: PaneSide = PaneSide.LEFT,
    val isDualPane: Boolean = true,
    val isRootEnabled: Boolean = false,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val bookmarks: List<BookmarkItem> = emptyList(),
    val activeDialog: FileManagerDialog? = null,
    val textEditor: TextEditorState? = null,
    val hexViewer: HexViewerState? = null,
    val diffViewer: DiffViewerState? = null,
    val imageViewer: ImageViewerState? = null,
    val scriptRunner: ScriptRunnerState? = null,
    val showDrawer: Boolean = false,
    val showInstalledApps: Boolean = false,
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val installedAppsLoading: Boolean = false,
    val rootStorage: StorageSpaceInfo? = null,
    val internalStorage: StorageSpaceInfo? = null,
    val activeDiskInfo: StorageSpaceInfo? = null,
    val highlightedPaths: Set<String> = emptySet(),
    val inlineFilterVisible: Boolean = false,
    val terminalPrefs: TerminalPreferences = TerminalPreferences(),
    val expansionPackLabel: String? = null,
    val toastMessage: String? = null,
) {
    val activePaneState: PaneState get() = if (activePane == PaneSide.LEFT) leftPane else rightPane
    val oppositePaneState: PaneState get() = if (activePane == PaneSide.LEFT) rightPane else leftPane
}

@Immutable
data class FileManagerTheme(
    val isKaorios: Boolean,
    val isMaterial: Boolean,
    val isDark: Boolean,
    val accentColor: Color,
    val rootColor: Color,
    val surfaceColor: Color,
    val dialogColor: Color,
    val cardColor: Color,
    val cardHighColor: Color,
    val borderColor: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val errorColor: Color,
    val cornerRadius: Dp,
)
