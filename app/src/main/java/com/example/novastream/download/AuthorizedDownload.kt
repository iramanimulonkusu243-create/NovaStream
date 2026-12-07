package com.example.novastream.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment

object AuthorizedDownload {
    fun enqueue(context: Context, rawUrl: String): Long? {
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return null
        if (uri.scheme != "https" && uri.scheme != "http") return null
        if (uri.host.isNullOrBlank()) return null

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val rawName = uri.lastPathSegment.orEmpty()
        val safeName = rawName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(100)
            .ifBlank { "novastream_" + System.currentTimeMillis() + ".file" }

        val request = DownloadManager.Request(uri)
            .setTitle(safeName)
            .setDescription("Téléchargement demandé dans NovaStream")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "NovaStream/$safeName")

        return runCatching { manager.enqueue(request) }.getOrNull()
    }
}
