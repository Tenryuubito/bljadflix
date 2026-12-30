import os
import sys
import tempfile
import unittest
from unittest.mock import MagicMock, patch

backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if backend_dir not in sys.path:
    sys.path.insert(0, backend_dir)

from database import DatabaseManager
from services.calendar_service import CalendarService, series_path


def _item(date, time, title, slug, season, episode, language, released):
    return {
        "date": date, "time": time, "title": title, "season": season, "episode": episode,
        "language": language, "released": released, **LANGUAGES.get(language, {}),
        "url": f"/anime/{slug}/staffel-{season}/episode-{episode}",
    }


LANGUAGES = {
    "Deutsch · Untertitel": {"audio_lang": "ja", "subtitle_lang": "de"},
    "Englisch · Untertitel": {"audio_lang": "ja", "subtitle_lang": "en"},
}

CALENDAR = {
    "2026-12-30": [
        _item("2026-12-30", "14:00", "Known Show", "known-show", 1, 5, "Englisch · Untertitel", False),
        _item("2026-12-30", "15:00", "Known Show", "known-show", 1, 5, "Deutsch · Untertitel", True),
    ],
    "2026-12-31": [
        _item("2026-12-31", "09:00", "New Show", "new-show", 2, 1, "Deutsch", False),
    ],
}


class TestCalendarService(unittest.TestCase):

    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        self.db = DatabaseManager(db_dir=self.temp_dir.name)
        self.db.init_db(sources=["aniworld", "sto", "filmo"])
        with self.db.get_content_connection("aniworld") as conn:
            conn.execute(
                "INSERT INTO content_index (title, description, cover_url, source_page_url, genre) VALUES (?, '', 'http://example.test/c.jpg', ?, '')",
                ("Known Show", "https://aniworld.to/anime/stream/known-show")
            )
            conn.commit()
            self.content_id = conn.execute("SELECT id FROM content_index").fetchone()[0]
        with self.db.get_user_connection() as conn:
            conn.execute("INSERT INTO watchlist (user_id, source, content_id, added_at) VALUES (7, 'aniworld', ?, 0)", (self.content_id,))
            conn.commit()
        indexer = MagicMock()
        indexer.base_url = "https://aniworld.to"
        indexer.fetch_with_retry.return_value.json.return_value = CALENDAR
        self.indexer_service = MagicMock()
        self.indexer_service.get_indexer.return_value = indexer
        self.service = CalendarService(self.db, self.indexer_service)

    def tearDown(self):
        self.temp_dir.cleanup()

    def test_merges_languages_and_maps_known_series(self):
        with patch("services.calendar_service.threading.Thread"):
            entries = self.service.get_calendar(user_id=7, source="aniworld")
        self.assertEqual(len(entries), 2)
        known = entries[0]
        self.assertEqual(known["content_id"], self.content_id)
        self.assertTrue(known["is_watchlisted"])
        self.assertEqual(known["cover_url"], "http://example.test/c.jpg")
        self.assertTrue(known["released"])
        self.assertEqual(known["time"], "14:00")
        self.assertEqual(known["languages"], ["Ger-Sub", "Eng-Sub"])
        self.assertEqual(entries[1]["languages"], ["Deutsch"])
        self.assertIsNone(entries[1]["content_id"])
        self.assertEqual(entries[1]["source"], "aniworld")

    def test_unknown_series_are_indexed_in_background(self):
        with patch("services.calendar_service.threading.Thread") as thread:
            self.service.get_calendar(user_id=7, source="aniworld")
            thread.call_args.kwargs["target"]()
        self.indexer_service.process_single_series_background.assert_called_once_with("https://aniworld.to/anime/new-show", "aniworld")

    def test_calendar_is_cached(self):
        with patch("services.calendar_service.threading.Thread"):
            self.service.get_calendar(user_id=7, source="aniworld")
            self.service.get_calendar(user_id=7, source="aniworld")
        self.assertEqual(self.indexer_service.get_indexer.return_value.fetch_with_retry.call_count, 1)

    def test_filmo_has_no_calendar(self):
        self.assertEqual(self.service.get_calendar(user_id=7, source="filmo"), [])

    def test_series_path(self):
        self.assertEqual(series_path("/serie/chicago-p-d/staffel-13/episode-17"), "/serie/chicago-p-d")
        self.assertEqual(series_path("/anime/stream/foo/staffel-1"), "/anime/foo")
        self.assertIsNone(series_path("/film/foo"))


if __name__ == "__main__":
    unittest.main()
