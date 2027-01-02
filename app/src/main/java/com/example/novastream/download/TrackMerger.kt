package com.example.novastream.download

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/** Réunit l'image d'un fichier et le son d'un autre dans un MP4, sans reconversion. */
object TrackMerger {
    fun merge(video: File, audio: File, output: File) {
        val muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val sources = ArrayList<MediaExtractor>()
        try {
            val tracks = listOf(video to "video/", audio to "audio/").map { (file, prefix) ->
                val extractor = MediaExtractor()
                sources += extractor
                extractor.setDataSource(file.path)
                val index = (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(prefix)
                } ?: throw IOException("piste absente")
                extractor.selectTrack(index)
                extractor to muxer.addTrack(extractor.getTrackFormat(index))
            }
            muxer.start()
            val buffer = ByteBuffer.allocate(4 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            // Image et son sont écrits dans l'ordre du temps : le téléphone n'a pas à garder une piste entière en attente.
            while (true) {
                val (extractor, track) = tracks.filter { it.first.sampleTime >= 0 }.minByOrNull { it.first.sampleTime } ?: break
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val sync = extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
                info.set(0, size, extractor.sampleTime, if (sync) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                muxer.writeSampleData(track, buffer, info)
                extractor.advance()
            }
            muxer.stop()
        } finally {
            sources.forEach { it.release() }
            muxer.release()
        }
    }
}
