package com.ptkdrake.valime.playback.torrent

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile
import kotlin.math.min

/**
 * Reads a [TorrentUris] address straight out of [TorrentEngine], with no HTTP in between.
 *
 * A loopback HTTP server would have worked too, but every HTTP stack in the player times a read
 * out, and a torrent legitimately goes quiet for longer than that while it finds peers or the piece
 * under a seek. Here a read simply waits for its piece, and the only thing that ends the wait is the
 * player cancelling the load.
 */
@UnstableApi
class TorrentDataSource : BaseDataSource(/* isNetwork = */ true) {
    private var torrent: OpenTorrent? = null
    private var file: RandomAccessFile? = null
    private var uri: Uri? = null
    private var position = 0L
    private var remaining = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        val request = TorrentUris.parse(dataSpec.uri.toString())
            ?: throw DataSourceException(PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE)
        transferInitializing(dataSpec)
        val open = try {
            TorrentEngine.open(request)
        } catch (e: InterruptedIOException) {
            throw e
        } catch (e: IOException) {
            throw DataSourceException(e, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        } catch (e: RuntimeException) {
            throw DataSourceException(e, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        }
        open.readers.incrementAndGet()
        torrent = open
        if (dataSpec.position > open.length) {
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        }
        file = TorrentEngine.openFile(open)
        position = dataSpec.position
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else open.length - position
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val open = torrent ?: throw IOException("Torrent data source is not open")
        val raf = file ?: throw IOException("Torrent data source is not open")
        val read = TorrentEngine.read(open, raf, position, buffer, offset, min(length.toLong(), remaining).toInt())
        if (read < 0) return C.RESULT_END_OF_INPUT
        position += read
        remaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        try {
            file?.close()
        } finally {
            file = null
            torrent?.let {
                it.touch()
                it.readers.decrementAndGet()
            }
            torrent = null
            uri = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}

/** Sends [TorrentUris] addresses to [TorrentDataSource] and everything else to [upstream]. */
@UnstableApi
class TorrentRoutingDataSource(private val upstream: DataSource) : DataSource {
    private val torrent = TorrentDataSource()
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
        torrent.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val target = if (TorrentUris.isTorrent(dataSpec.uri.toString())) torrent else upstream
        active = target
        return target.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        (active ?: throw IOException("Data source is not open")).read(buffer, offset, length)

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            active?.close()
        } finally {
            active = null
        }
    }
}
