// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.network

import android.util.Base64
import android.util.Xml
import com.flint.player.util.Logger
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/** One item of a WebDAV folder listing. [url] is absolute and has no login in it. */
class DavItem(val url: String, val isDirectory: Boolean)

/**
 * A small WebDAV reader: lists a folder with PROPFIND (Depth 1). libVLC has no WebDAV folder
 * browser, so this fills that gap. Playing a file needs nothing special, it is a normal http(s)
 * link and libVLC streams it.
 */
object WebDavClient {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private const val BODY =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
            "<d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/></d:prop></d:propfind>"

    /** Lists [url]. Returns null when the server can't be reached or refuses the request. */
    fun list(url: String, server: NetworkServer): List<DavItem>? {
        return try {
            val builder = Request.Builder()
                .url(NetworkAuth.strip(url))
                .method("PROPFIND", BODY.toRequestBody("application/xml; charset=utf-8".toMediaType()))
                .header("Depth", "1")
            if (server.username.isNotEmpty()) {
                val raw = "${server.username}:${server.password}".toByteArray(Charsets.UTF_8)
                builder.header("Authorization", "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP))
            }
            client.newCall(builder.build()).execute().use { response ->
                // 207 Multi-Status is the normal answer; some servers send a plain 200
                if (response.code != 207 && response.code != 200) {
                    Logger.warn("WebDavClient", "PROPFIND $url answered ${response.code}")
                    return null
                }
                val text = response.body?.string() ?: return null
                parse(text, NetworkAuth.strip(url))
            }
        } catch (e: Exception) {
            Logger.warn("WebDavClient", "Could not list $url", e)
            null
        }
    }

    /** Reads a Multi-Status answer. The folder itself is left out. */
    internal fun parse(xml: String, requestUrl: String): List<DavItem> {
        val result = ArrayList<DavItem>()
        val self = normalizedPath(requestUrl)
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var href: String? = null
        var directory = false
        var inResponse = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (localName(parser.name)) {
                    "response" -> { inResponse = true; href = null; directory = false }
                    "href" -> if (inResponse && href == null) href = parser.nextText().trim()
                    "collection" -> if (inResponse) directory = true
                }
                XmlPullParser.END_TAG -> if (localName(parser.name) == "response") {
                    inResponse = false
                    val h = href
                    if (!h.isNullOrEmpty()) {
                        val absolute = resolve(requestUrl, h)
                        if (absolute != null && normalizedPath(absolute) != self) {
                            result.add(DavItem(absolute, directory))
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun localName(name: String): String = name.substringAfter(':').lowercase()

    private fun resolve(base: String, href: String): String? = try {
        URI(base).resolve(href.replace(" ", "%20")).toString()
    } catch (e: Exception) {
        null
    }

    private fun normalizedPath(url: String): String {
        val path = runCatching { URI(url.replace(" ", "%20")).rawPath }.getOrNull() ?: url
        val decoded = runCatching { URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }.getOrDefault(path)
        return decoded.trimEnd('/')
    }
}
