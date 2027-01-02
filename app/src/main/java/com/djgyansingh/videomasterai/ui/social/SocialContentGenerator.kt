
package com.djgyansingh.videomasterai.ui.social

enum class SocialPlatform(val label: String) {
    INSTAGRAM("Instagram"),
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook"),
    GENERAL("General")
}

data class SocialContentDraft(
    val title: String,
    val description: String,
    val hashtags: String
)

object SocialContentGenerator {

    fun create(
        topic: String,
        platform: SocialPlatform
    ): SocialContentDraft {

        val subject = topic.trim()

        require(subject.isNotBlank()) {
            "वीडियो का विषय लिखें।"
        }

        val words = subject.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 1 }
            .take(6)

        val topicTags = words.map { word ->
            "#$word"
        }

        val platformTags = when (platform) {

            SocialPlatform.INSTAGRAM -> listOf(
                "#reels",
                "#instagram",
                "#viral",
                "#trending",
                "#creator"
            )

            SocialPlatform.YOUTUBE -> listOf(
                "#shorts",
                "#youtube",
                "#youtubeshorts",
                "#subscribe",
                "#trending"
            )

            SocialPlatform.FACEBOOK -> listOf(
                "#facebook",
                "#viralvideo",
                "#trending",
                "#creator"
            )

            SocialPlatform.GENERAL -> listOf(
                "#DJGyanSingh",
                "#VideoMasterAI",
                "#viral",
                "#trending"
            )
        }

        val hashtags = (
            platformTags + topicTags
        ).distinct().joinToString(" ")

        val title = when (platform) {

            SocialPlatform.INSTAGRAM ->
                "$subject 🔥 | Amazing Reel | Must Watch"

            SocialPlatform.YOUTUBE ->
                "$subject | DJ Gyan Singh | Must Watch"

            SocialPlatform.FACEBOOK ->
                "$subject ❤️ | Amazing Video"

            SocialPlatform.GENERAL ->
                "$subject ✨ | DJ Gyan Singh"
        }

        val description = when (platform) {

            SocialPlatform.INSTAGRAM ->
                """
                🔥 देखिए हमारी नई Reel!

                $subject

                वीडियो पसंद आए तो Like, Share और Follow करें।

                """.trimIndent()

            SocialPlatform.YOUTUBE ->
                """
                Welcome to DJ Gyan Singh Studio!

                आज की वीडियो: $subject

                वीडियो पसंद आए तो Like, Share और Subscribe करें।

                """.trimIndent()

            SocialPlatform.FACEBOOK ->
                """
                नमस्कार दोस्तों!

                आज आपके लिए: $subject

                अपनी राय Comment में बताएं और वीडियो Share करें।

                """.trimIndent()

            SocialPlatform.GENERAL ->
                """
                प्रस्तुत है: $subject

                वीडियो देखें और अपना Support दें।

                """.trimIndent()
        }

        return SocialContentDraft(
            title = title,
            description = description,
            hashtags = hashtags
        )
    }
}
