package com.ptkdrake.valime.playback.torrent

import android.content.Context
import com.ptkdrake.valime.data.torrent.TorrentFileEntry
import com.ptkdrake.valime.data.torrent.pickEpisodeFile
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.swig.error_code
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.min

/** What the swarm behind the playing episode is doing, for the player's buffering readout. */
data class TorrentStats(
    val peers: Int,
    val seeds: Int,
    val downloadBytesPerSecond: Long,
    val uploadBytesPerSecond: Long,
    /** 0..1 of the playing file, or null before the file list has arrived. */
    val fileProgress: Float?,
    val hasMetadata: Boolean,
)

/** One file of one torrent, opened for playback. */
class OpenTorrent internal constructor(
    internal val key: String,
    internal val infoHash: String,
    internal val handle: TorrentHandle,
    internal val fileIndex: Int,
    /** Where the file starts in the torrent's byte space; pieces are counted in that space. */
    internal val fileOffset: Long,
    val length: Long,
    internal val pieceLength: Int,
    internal val file: File,
    val fileName: String,
) {
    internal val readers = AtomicInteger()
    @Volatile internal var lastTouchedAt = System.currentTimeMillis()
    @Volatile internal var removed = false
    @Volatile internal var scheduledFrom = -1
    internal val firstPiece: Int get() = (fileOffset / pieceLength).toInt()
    internal val lastPiece: Int get() = ((fileOffset + length - 1).coerceAtLeast(fileOffset) / pieceLength).toInt()

    internal fun touch() {
        lastTouchedAt = System.currentTimeMillis()
    }
}

/**
 * The app's one BitTorrent session, run on demand for torrent playback.
 *
 * Streaming is piece deadlines rather than sequential download: the file is fetched in whatever
 * order the swarm can serve it, and the pieces under the read position are given deadlines so
 * libtorrent asks the fastest peers for them first. That is what lets a seek play within seconds
 * instead of waiting for everything before it.
 *
 * The session lives only as long as something is being watched. A file no player has read for a
 * minute is dropped from the session (its bytes stay on disk, in the cache directory, so coming back
 * to it does not download it again), and the session itself stops two minutes after its last file
 * went — which is also when this device stops uploading to anyone.
 */
object TorrentEngine {
    private const val METADATA_TIMEOUT_MS = 90_000L
    /** For a caller that cannot be interrupted, such as the proxy once its socket is closed. */
    private const val READER_GONE = "Torrent reader went away"
    private const val IDLE_RELEASE_MS = 60_000L
    private const val SESSION_IDLE_STOP_MS = 120_000L
    private const val READ_AHEAD_BYTES = 24L * 1024 * 1024

    @Volatile private var appContext: Context? = null
    private val sessionLock = Any()
    private val pieceSignal = Object()
    @Volatile private var session: SessionManager? = null
    private var ticker: ScheduledExecutorService? = null
    @Volatile private var lastActivityAt = 0L
    private val open = ConcurrentHashMap<String, OpenTorrent>()

    private val _stats = MutableStateFlow<TorrentStats?>(null)
    val stats: StateFlow<TorrentStats?> = _stats.asStateFlow()

    /** Bytes per second this device uploads while streaming; 0 is libtorrent's "unlimited". */
    @Volatile var uploadLimitBytesPerSecond: () -> Int = { 100 * 1024 }

    /** How much finished and partial torrent data may sit in the cache directory. */
    @Volatile var cacheLimitBytes: () -> Long = { 4L * 1024 * 1024 * 1024 }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun cacheDirectory(): File? = appContext?.let { File(it.cacheDir, "torrents") }

    /** Bytes the torrent cache holds right now. */
    fun cacheSize(): Long = cacheDirectory()?.walkBottomUp()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    /** Drops everything not being read right now. */
    fun clearCache() {
        val active = open.values.map { it.infoHash }.toSet()
        cacheDirectory()?.listFiles()?.filter { it.name !in active }?.forEach { it.deleteRecursively() }
    }

    fun applyUploadLimit() {
        session?.uploadRateLimit(uploadLimitBytesPerSecond())
    }

    private val listener = object : AlertListener {
        override fun types(): IntArray = intArrayOf(
            AlertType.PIECE_FINISHED.swig(),
            AlertType.METADATA_RECEIVED.swig(),
            AlertType.TORRENT_ERROR.swig(),
            AlertType.FILE_ERROR.swig(),
        )

        override fun alert(alert: Alert<*>) {
            when (alert.type()) {
                AlertType.TORRENT_ERROR, AlertType.FILE_ERROR -> DiagnosticsLog.event("Torrent alert ${alert.type()} ${alert.message()}")
                else -> Unit
            }
            synchronized(pieceSignal) { pieceSignal.notifyAll() }
        }
    }

    private fun session(): SessionManager = synchronized(sessionLock) {
        session?.takeIf { it.isRunning }?.let { return it }
        val manager = SessionManager(false)
        manager.addListener(listener)
        val pack = SettingsPack()
            .uploadRateLimit(uploadLimitBytesPerSecond())
            .connectionsLimit(200)
            .activeDownloads(4)
            .activeSeeds(4)
        manager.start(SessionParams(pack))
        session = manager
        lastActivityAt = System.currentTimeMillis()
        ticker = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "valime-torrent-tick").apply { isDaemon = true } }
            .also { it.scheduleWithFixedDelay(::tick, 1, 1, TimeUnit.SECONDS) }
        DiagnosticsLog.event("Torrent session started")
        manager
    }

    /**
     * Opens [request]'s episode file, joining the swarm and waiting for the file list if needed.
     * Blocks; an interrupt (the player releasing the load) ends the wait with [InterruptedIOException].
     */
    @Throws(IOException::class)
    fun open(request: TorrentStreamRequest, cancelled: () -> Boolean = { false }): OpenTorrent {
        val key = request.infoHash + ":" + (request.fileName ?: request.episode ?: "")
        open[key]?.takeUnless { it.removed }?.let {
            it.touch()
            return it
        }
        val context = appContext ?: throw IOException("Torrent engine is not initialised")
        val manager = session()
        lastActivityAt = System.currentTimeMillis()
        // A new release opening means the player moved on; one nobody is reading would otherwise
        // keep downloading for a minute and take the bandwidth the new one needs to start.
        open.values.filter { it.key != key && it.readers.get() == 0 && !it.removed }
            .forEach { runCatching { release(manager, it) } }
        val directory = File(File(context.cacheDir, "torrents"), request.infoHash).apply {
            mkdirs()
            setLastModified(System.currentTimeMillis())
        }
        val handle = manager.find(Sha1Hash.parseHex(request.infoHash))?.takeIf { it.isValid } ?: run {
            val params = AddTorrentParams.parseMagnetUri(request.magnet)
            params.savePath = directory.absolutePath
            params.flags = params.flags.or_(TorrentFlags.DEFAULT_DONT_DOWNLOAD)
            val error = error_code()
            val added = manager.swig().add_torrent(params.swig(), error)
            if (error.value() != 0) throw IOException("Could not add torrent: ${error.message()}")
            TorrentHandle(added)
        }
        val startedAt = System.currentTimeMillis()
        while (!handle.status().hasMetadata()) {
            if (System.currentTimeMillis() - startedAt > METADATA_TIMEOUT_MS) {
                throw IOException("No peer sent this torrent's file list in ${METADATA_TIMEOUT_MS / 1000}s")
            }
            if (cancelled()) throw IOException(READER_GONE)
            waitForSignal(500)
        }
        val info = handle.torrentFile() ?: throw IOException("Torrent metadata vanished")
        val storage = info.files()
        val entries = (0 until storage.numFiles()).map { TorrentFileEntry(it, storage.filePath(it), storage.fileSize(it)) }
        val index = pickEpisodeFile(entries, request.episode, request.fileName)
            ?: throw IOException("This torrent has no file for episode ${request.episode}")
        val keep = open.values.filter { it.infoHash == request.infoHash && !it.removed }.map { it.fileIndex }.toSet() + index
        handle.prioritizeFiles(Array(storage.numFiles()) { if (it in keep) Priority.DEFAULT else Priority.IGNORE })
        val torrent = OpenTorrent(
            key = key,
            infoHash = request.infoHash,
            handle = handle,
            fileIndex = index,
            fileOffset = storage.fileOffset(index),
            length = storage.fileSize(index),
            pieceLength = info.pieceLength(),
            file = File(storage.filePath(index, directory.absolutePath)),
            fileName = storage.fileName(index),
        )
        // A Matroska file's index and an MP4's moov box are often at the end; the player reads them
        // before the first frame, so the tail is asked for alongside the head.
        listOf(torrent.firstPiece, torrent.firstPiece + 1, torrent.lastPiece - 1, torrent.lastPiece)
            .filter { it in torrent.firstPiece..torrent.lastPiece }
            .distinct()
            .forEachIndexed { i, piece -> handle.setPieceDeadline(piece, 200 * (i + 1)) }
        open[key] = torrent
        DiagnosticsLog.event(
            category = "torrent",
            name = "torrent.open",
            attributes = mapOf(
                "hash" to request.infoHash.take(12),
                "file" to torrent.fileName,
                "bytes" to torrent.length,
                "pieceBytes" to torrent.pieceLength,
                "metadataMs" to (System.currentTimeMillis() - startedAt),
            ),
        )
        trimCache()
        return torrent
    }

    /**
     * Reads up to [length] bytes of [torrent]'s file at [position] into [buffer], waiting for the
     * piece underneath to arrive. Never crosses a piece boundary, so a partly downloaded range is
     * never read.
     */
    @Throws(IOException::class)
    fun read(
        torrent: OpenTorrent,
        file: RandomAccessFile,
        position: Long,
        buffer: ByteArray,
        offset: Int,
        length: Int,
        cancelled: () -> Boolean = { false },
    ): Int {
        if (position >= torrent.length) return -1
        torrent.touch()
        lastActivityAt = System.currentTimeMillis()
        val absolute = torrent.fileOffset + position
        val piece = (absolute / torrent.pieceLength).toInt()
        schedule(torrent, piece)
        while (!torrent.handle.havePiece(piece)) {
            if (torrent.removed) throw IOException("Torrent was closed")
            if (cancelled()) throw IOException(READER_GONE)
            waitForSignal(500)
            torrent.touch()
        }
        val pieceEnd = (piece + 1).toLong() * torrent.pieceLength
        val available = min(pieceEnd - absolute, torrent.length - position)
        val count = min(length.toLong(), available).toInt()
        file.seek(position)
        return file.read(buffer, offset, count)
    }

    internal fun openFile(torrent: OpenTorrent, cancelled: () -> Boolean = { false }): RandomAccessFile {
        // libtorrent creates the file on its first write; wait for the first piece rather than race it.
        val startedAt = System.currentTimeMillis()
        while (!torrent.file.exists()) {
            if (torrent.removed) throw IOException("Torrent was closed")
            if (System.currentTimeMillis() - startedAt > METADATA_TIMEOUT_MS) throw IOException("Torrent file never appeared")
            if (cancelled()) throw IOException(READER_GONE)
            schedule(torrent, torrent.firstPiece)
            waitForSignal(500)
        }
        return RandomAccessFile(torrent.file, "r")
    }

    private fun schedule(torrent: OpenTorrent, piece: Int) {
        val previous = torrent.scheduledFrom
        if (piece == previous) return
        val ahead = (READ_AHEAD_BYTES / torrent.pieceLength).toInt().coerceIn(4, 48)
        // Far from the last window is a seek: the old deadlines would only compete with the new ones.
        if (previous >= 0 && abs(piece - previous) > ahead) torrent.handle.clearPieceDeadlines()
        for (i in 0 until ahead) {
            val p = piece + i
            if (p > torrent.lastPiece) break
            if (!torrent.handle.havePiece(p)) torrent.handle.setPieceDeadline(p, 250 + i * 120)
        }
        torrent.scheduledFrom = piece
    }

    private fun waitForSignal(ms: Long) {
        try {
            synchronized(pieceSignal) { pieceSignal.wait(ms) }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Torrent read interrupted")
        }
        if (Thread.currentThread().isInterrupted) throw InterruptedIOException("Torrent read interrupted")
    }

    private fun tick() {
        runCatching {
            val now = System.currentTimeMillis()
            val manager = session ?: return
            for (torrent in open.values) {
                if (torrent.readers.get() == 0 && now - torrent.lastTouchedAt > IDLE_RELEASE_MS) release(manager, torrent)
            }
            val playing = open.values.filter { !it.removed }.maxByOrNull { it.lastTouchedAt }
            _stats.value = playing?.let { torrent ->
                val status = torrent.handle.status()
                val done = runCatching { torrent.handle.fileProgress()[torrent.fileIndex] }.getOrNull()
                TorrentStats(
                    peers = status.numPeers(),
                    seeds = status.numSeeds(),
                    downloadBytesPerSecond = status.downloadPayloadRate().toLong(),
                    uploadBytesPerSecond = status.uploadPayloadRate().toLong(),
                    fileProgress = done?.let { (it.toFloat() / torrent.length.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    hasMetadata = status.hasMetadata(),
                )
            }
            if (open.isEmpty() && now - lastActivityAt > SESSION_IDLE_STOP_MS) stopSession()
        }.onFailure { DiagnosticsLog.throwable("Torrent tick failed", it) }
    }

    private fun release(manager: SessionManager, torrent: OpenTorrent) {
        torrent.removed = true
        open.remove(torrent.key)
        if (open.values.none { it.infoHash == torrent.infoHash }) {
            runCatching { manager.remove(torrent.handle) }
        }
        synchronized(pieceSignal) { pieceSignal.notifyAll() }
        DiagnosticsLog.event("Torrent released ${torrent.infoHash.take(12)} file=${torrent.fileName}")
        trimCache()
    }

    private fun stopSession() {
        synchronized(sessionLock) {
            val manager = session ?: return
            session = null
            ticker?.shutdown()
            ticker = null
            _stats.value = null
            runCatching { manager.stop() }
            DiagnosticsLog.event("Torrent session stopped")
        }
    }

    /** Deletes the least recently opened torrents until the cache is under its limit. */
    private fun trimCache() {
        runCatching {
            val root = cacheDirectory() ?: return
            val active = open.values.map { it.infoHash }.toSet()
            val limit = cacheLimitBytes()
            val dirs = root.listFiles()?.filter { it.isDirectory } ?: return
            val sizes = dirs.associateWith { dir -> dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } }
            var total = sizes.values.sum()
            for (dir in dirs.sortedBy { it.lastModified() }) {
                if (total <= limit) break
                if (dir.name in active) continue
                dir.deleteRecursively()
                total -= sizes.getValue(dir)
            }
        }.onFailure { DiagnosticsLog.throwable("Torrent cache trim failed", it) }
    }
}
