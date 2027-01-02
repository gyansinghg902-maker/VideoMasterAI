
package com.djgyansingh.videomasterai.ui.social

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL

data class SocialTrend(
    val query: String,
    val approximateTraffic: String,
    val publishedAt: String
)

object SocialTrendRepository {

    private const val FEED_URL =
        "https://trends.google.com/trending/rss?geo=IN"

    private const val FEED_NAMESPACE =
        "https://trends.google.com/trending/rss"

    suspend fun fetchIndiaTrends(): List<SocialTrend> =
        withContext(Dispatchers.IO) {

            val connection =
                URL(FEED_URL).openConnection() as HttpURLConnection

            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 12000
                connection.readTimeout = 15000

                connection.setRequestProperty(
                    "User-Agent",
                    "VideoMasterAI/1.0"
                )

                connection.setRequestProperty(
                    "Accept",
                    "application/rss+xml, application/xml"
                )

                check(connection.responseCode in 200..299) {
                    "Google Trends HTTP ${connection.responseCode}"
                }

                connection.inputStream.use { input ->

                    val parser = Xml.newPullParser()

                    parser.setFeature(
                        XmlPullParser.FEATURE_PROCESS_NAMESPACES,
                        true
                    )

                    parser.setInput(input, null)

                    val results = mutableListOf<SocialTrend>()

                    var event = parser.eventType

                    while (event != XmlPullParser.END_DOCUMENT) {

                        if (
                            event == XmlPullParser.START_TAG &&
                            parser.name == "item"
                        ) {

                            var query = ""
                            var traffic = ""
                            var published = ""
                            var depth = 1

                            while (depth > 0) {

                                event = parser.next()

                                when (event) {

                                    XmlPullParser.START_TAG -> {
                                        depth++

                                        when {
                                            parser.name == "title" &&
                                                depth == 2 -> {
                                                query = parser.nextText().trim()
                                                depth--
                                            }

                                            parser.name == "approx_traffic" &&
                                                (
                                                    parser.namespace == FEED_NAMESPACE ||
                                                    parser.prefix == "ht"
                                                ) &&
                                                depth == 2 -> {
                                                traffic = parser.nextText().trim()
                                                depth--
                                            }

                                            parser.name == "pubDate" &&
                                                depth == 2 -> {
                                                published = parser.nextText().trim()
                                                depth--
                                            }
                                        }
                                    }

                                    XmlPullParser.END_TAG -> depth--
                                }
                            }

                            if (query.isNotBlank()) {
                                results.add(
                                    SocialTrend(
                                        query = query,
                                        approximateTraffic = traffic,
                                        publishedAt = published
                                    )
                                )
                            }
                        }

                        event = parser.next()
                    }

                    results
                }

            } finally {
                connection.disconnect()
            }
        }
}
