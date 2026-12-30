import os
import sys
import tempfile
import unittest
from unittest.mock import patch, MagicMock

backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if backend_dir not in sys.path:
    sys.path.insert(0, backend_dir)

from database import DatabaseManager
from config import Config
from services.indexers.aniworld_indexer import AniWorldIndexer

class TestAniWorldIndexer(unittest.TestCase):

    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        self.db = DatabaseManager(db_dir=self.temp_dir.name)
        self.db.init_db(sources=["aniworld"])
        
        self.config_mock = MagicMock(spec=Config)
        self.config_mock.sources = {
            "aniworld": {"id": "aniworld", "name": "AniWorld", "url": "https://aniworld.to"}
        }
        self.indexer = AniWorldIndexer(self.db, self.config_mock)

    def tearDown(self):
        self.temp_dir.cleanup()

    @patch.object(AniWorldIndexer, 'fetch_with_retry')
    def test_process_single_series_with_seasons_and_episodes(self, mock_fetch):
        detail_html = """
        <html>
            <head><title>Attack on Titan - AniWorld</title></head>
            <body>
                <h1>Attack on Titan</h1>
                <span class="description-text">Humanity vs Giants</span>
                <div class="seriesCoverBox"><img src="/public/img/cover.jpg" /></div>
                <a href="/genre/action">Action</a>
                <div id="season-nav">
                    <a href="/anime/stream/attack-on-titan/staffel-1">Staffel 1</a>
                    <a href="/anime/stream/attack-on-titan/staffel-2">Staffel 2</a>
                    <a href="/anime/stream/attack-on-titan/filme">Filme</a>
                </div>
                <table class="episode-table">
                    <tr class="episode-row" onclick="window.location='/anime/stream/attack-on-titan/staffel-1/episode-1'">
                        <td><strong class="episode-title-ger">Die Erneuerung</strong></td>
                    </tr>
                    <tr class="episode-row" onclick="window.location='/anime/stream/attack-on-titan/staffel-1/episode-2'">
                        <td><strong class="episode-title-ger">Jener Tag</strong></td>
                    </tr>
                </table>
            </body>
        </html>
        """

        s2_html = """
        <html>
            <body>
                <table class="episode-table">
                    <tr class="episode-row" onclick="window.location='/anime/stream/attack-on-titan/staffel-2/episode-1'">
                        <td><strong class="episode-title-ger">Bestien-Titan</strong></td>
                    </tr>
                </table>
            </body>
        </html>
        """

        filme_html = """
        <html>
            <body>
                <table class="episode-table">
                    <tr class="episode-row" onclick="window.location='/anime/stream/attack-on-titan/filme/film-1'">
                        <td><strong class="episode-title-ger">Feuerroter Pfeil und Bogen</strong></td>
                    </tr>
                </table>
            </body>
        </html>
        """

        def side_effect(url):
            res = MagicMock()
            if "staffel-2" in url:
                res.text = s2_html
            elif "filme" in url:
                res.text = filme_html
            else:
                res.text = detail_html
            return res

        mock_fetch.side_effect = side_effect

        s_url = "https://aniworld.to/anime/stream/attack-on-titan"
        url, success, msg = self.indexer.process_single_series(s_url)

        self.assertTrue(success)
        self.assertIn("Episoden", msg)

        with self.db.get_content_connection("aniworld", row_factory=True) as conn:
            cursor = conn.cursor()
            cursor.execute("SELECT * FROM content_index WHERE source_page_url = ?", (s_url,))
            content = cursor.fetchone()
            self.assertIsNotNone(content)
            self.assertEqual(content["title"], "Attack on Titan")
            self.assertEqual(content["cover_url"], "https://aniworld.to/public/img/cover.jpg")

            cursor.execute("SELECT * FROM episodes WHERE content_id = ? ORDER BY season_number, episode_number", (content["id"],))
            episodes = [dict(r) for r in cursor.fetchall()]

            self.assertEqual(len(episodes), 4)

            s0_eps = [e for e in episodes if e["season_number"] == 0]
            s1_eps = [e for e in episodes if e["season_number"] == 1]
            s2_eps = [e for e in episodes if e["season_number"] == 2]

            self.assertEqual(len(s0_eps), 1)
            self.assertEqual(s0_eps[0]["title"], "Feuerroter Pfeil und Bogen")

            self.assertEqual(len(s1_eps), 2)
            self.assertEqual(s1_eps[0]["title"], "Die Erneuerung")
            self.assertEqual(s1_eps[1]["title"], "Jener Tag")

            self.assertEqual(len(s2_eps), 1)
            self.assertEqual(s2_eps[0]["title"], "Bestien-Titan")

    @patch.object(AniWorldIndexer, 'fetch_with_retry')
    def test_relative_url_joining(self, mock_fetch):
        detail_html = """
        <html>
            <head><title>Demo Anime</title></head>
            <body>
                <h1>Demo Anime</h1>
                <div id="season-nav">
                    <a href="staffel-1">Staffel 1</a>
                </div>
                <table class="episode-table">
                    <tr class="episode-row">
                        <td><a href="episode-1"><strong class="episode-title-ger">Episode One</strong></a></td>
                    </tr>
                </table>
            </body>
        </html>
        """
        res = MagicMock()
        res.text = detail_html
        mock_fetch.return_value = res

        s_url = "https://aniworld.to/anime/stream/demo-anime/"
        self.indexer.process_single_series(s_url)

        with self.db.get_content_connection("aniworld", row_factory=True) as conn:
            cursor = conn.cursor()
            cursor.execute("SELECT episode_url FROM episodes")
            row = cursor.fetchone()
            self.assertIsNotNone(row)
            self.assertEqual(row["episode_url"], "https://aniworld.to/anime/stream/demo-anime/episode-1")

    @patch.object(AniWorldIndexer, 'fetch_with_retry')
    def test_current_layout_with_poster_and_plain_series_urls(self, mock_fetch):
        detail_html = """
        <html>
            <head><title>Bleach Staffel 1 | AniWorld</title></head>
            <body>
                <h1>Bleach</h1>
                <div class="series-hero__poster"><picture><source srcset="/media/a.avif"><img class="img-fluid w-100" src="/media/images/channel/desktop/bleach?format=jpg" alt="Bleach"></picture></div>
                <a href="/genre/action">Action</a>
                <a href="/genre/gersub">SUB
                Deutsche Untertitel</a>
                <a href="/anime/bleach/staffel-1">1</a>
                <table class="episode-table">
                    <tr class="episode-row" onclick="window.location='/anime/bleach/staffel-1/episode-1'">
                        <th>1</th><td><strong class="episode-title-ger">Der Tag</strong></td>
                    </tr>
                </table>
            </body>
        </html>
        """
        res = MagicMock()
        res.text = detail_html
        mock_fetch.return_value = res

        s_url = "https://aniworld.to/anime/bleach"
        url, success, _ = self.indexer.process_single_series(s_url)
        self.assertTrue(success)

        with self.db.get_content_connection("aniworld", row_factory=True) as conn:
            cursor = conn.cursor()
            cursor.execute("SELECT cover_url, genre FROM content_index WHERE source_page_url = ?", (s_url,))
            row = cursor.fetchone()
            self.assertEqual(row["cover_url"], "https://aniworld.to/media/images/channel/desktop/bleach?format=jpg")
            self.assertEqual(row["genre"], "Action")
            cursor.execute("SELECT season_number, episode_number, title, episode_url FROM episodes")
            self.assertEqual(
                tuple(cursor.fetchone()),
                (1, 1, "Der Tag", "https://aniworld.to/anime/bleach/staffel-1/episode-1")
            )

    @patch.object(AniWorldIndexer, 'process_single_series')
    @patch.object(AniWorldIndexer, 'fetch_with_retry')
    def test_catalog_collects_only_series_pages(self, mock_fetch, mock_process):
        res = MagicMock()
        res.text = """
        <a href="/anime/bleach">Bleach</a>
        <a href="/anime/naruto/">Naruto</a>
        <a href="/anime/bleach/staffel-1">Staffel</a>
        <a href="/genre/action">Action</a>
        <a href="https://aniworld.to/anime/stream/one-piece">One Piece</a>
        """
        mock_fetch.return_value = res
        mock_process.side_effect = lambda url: (url, True, "ok")

        self.indexer.scrape_all_series(incremental=False)

        called = sorted(c.args[0] for c in mock_process.call_args_list)
        self.assertEqual(called, [
            "https://aniworld.to/anime/bleach",
            "https://aniworld.to/anime/naruto/",
            "https://aniworld.to/anime/stream/one-piece",
        ])
        mock_fetch.assert_called_once_with("https://aniworld.to/animes")

if __name__ == "__main__":
    unittest.main()
