package com.shadow.firetv

import com.google.gson.Gson
import com.shadow.firetv.core.model.Episode
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeParsingTest {

    @Test
    fun `backend episode json can be parsed and copied`() {
        val json = """
            {"id": 11356, "content_id": 406, "season_number": 1, "episode_number": 1,
             "title": "Episode Eins", "episode_url": "http://example.test/serie/x/staffel-1/episode-1",
             "is_completed": false, "progress_seconds": 0.0, "duration_seconds": 0.0, "last_watched_at": 0.0}
        """.trimIndent()

        val episode = Gson().fromJson(json, Episode::class.java)
        val updated = episode.copy(progress_seconds = 120f, duration_seconds = 1400f)

        assertEquals(120f, updated.progress_seconds)
        assertEquals("http://example.test/serie/x/staffel-1/episode-1", updated.episode_url)
    }
}
