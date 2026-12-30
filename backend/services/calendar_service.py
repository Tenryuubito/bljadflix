import threading
import time
from typing import Dict, List, Optional

from database import DatabaseManager
from services.indexer_service import IndexerService

CALENDAR_SOURCES = {"aniworld", "sto"}
CALENDAR_CACHE_SECONDS = 3600


def series_path(url: str) -> Optional[str]:
    parts = [p for p in url.split("?")[0].split("/") if p]
    if len(parts) < 2 or parts[0] not in ("anime", "serie"):
        return None
    slug = parts[2] if parts[1] == "stream" and len(parts) > 2 else parts[1]
    return f"/{parts[0]}/{slug}"


LANGUAGE_ORDER = ["Deutsch", "Ger-Sub", "Englisch", "Eng-Sub"]


def language_label(item: dict) -> str:
    subtitle = item.get("subtitle_lang")
    if subtitle:
        return "Ger-Sub" if subtitle == "de" else "Eng-Sub" if subtitle == "en" else f"{subtitle.upper()}-Sub"
    audio = item.get("audio_lang")
    if audio:
        return "Deutsch" if audio == "de" else "Englisch" if audio == "en" else audio.upper()
    return item.get("language") or ""


def series_slug(url: str) -> str:
    return url.rstrip("/").split("/")[-1]


class CalendarService:
    def __init__(self, db: DatabaseManager, indexer_service: IndexerService):
        self.db = db
        self.indexer_service = indexer_service
        self.lock = threading.Lock()
        self.cache: Dict[str, tuple] = {}

    def _fetch(self, source: str) -> Dict[str, list]:
        indexer = self.indexer_service.get_indexer(source)
        return indexer.fetch_with_retry(f"{indexer.base_url}/api/calendar").json()

    def _raw_calendar(self, source: str) -> Dict[str, list]:
        with self.lock:
            cached = self.cache.get(source)
            if cached and time.time() - cached[0] < CALENDAR_CACHE_SECONDS:
                return cached[1]
        data = self._fetch(source)
        with self.lock:
            self.cache[source] = (time.time(), data)
        return data

    def _contents(self, source: str) -> Dict[str, tuple]:
        with self.db.get_content_connection(source) as conn:
            rows = conn.execute("SELECT id, source_page_url, cover_url FROM content_index").fetchall()
        return {series_slug(url): (cid, cover) for cid, url, cover in rows if url}

    def _watchlist_ids(self, user_id: int, source: str) -> set:
        with self.db.get_user_connection() as conn:
            rows = conn.execute("SELECT content_id FROM watchlist WHERE user_id = ? AND source = ?", (user_id, source)).fetchall()
        return {row[0] for row in rows}

    def _index_missing(self, source: str, paths: List[str]):
        if not paths:
            return
        base_url = self.indexer_service.get_indexer(source).base_url

        def run():
            for path in paths:
                self.indexer_service.process_single_series_background(base_url + path, source)

        threading.Thread(target=run, daemon=True).start()

    def get_calendar(self, user_id: int, source: Optional[str]) -> List[Dict]:
        clean = self.db.sanitize_source(source)
        if clean not in CALENDAR_SOURCES:
            return []
        raw = self._raw_calendar(clean)
        contents = self._contents(clean)
        watchlist = self._watchlist_ids(user_id, clean)
        entries: Dict[tuple, Dict] = {}
        missing: List[str] = []
        for items in raw.values():
            for item in items:
                path = series_path(item.get("url", ""))
                if not path:
                    continue
                key = (path, item.get("season"), item.get("episode"))
                language = language_label(item)
                entry = entries.get(key)
                if entry:
                    if language and language not in entry["languages"]:
                        entry["languages"].append(language)
                    entry["released"] = entry["released"] or bool(item.get("released"))
                    if (item.get("date"), item.get("time")) < (entry["date"], entry["time"]):
                        entry["date"], entry["time"] = item.get("date"), item.get("time")
                    continue
                content_id, cover_url = contents.get(series_slug(path), (None, None))
                if content_id is None and path not in missing:
                    missing.append(path)
                entries[key] = {
                    "date": item.get("date") or "",
                    "time": item.get("time") or "",
                    "title": item.get("title") or "",
                    "season": int(item.get("season") or 0),
                    "episode": int(item.get("episode") or 0),
                    "languages": [language] if language else [],
                    "released": bool(item.get("released")),
                    "source": clean,
                    "content_id": content_id,
                    "cover_url": cover_url,
                    "is_watchlisted": content_id in watchlist,
                }
        self._index_missing(clean, missing)
        for entry in entries.values():
            entry["languages"].sort(key=lambda lang: LANGUAGE_ORDER.index(lang) if lang in LANGUAGE_ORDER else len(LANGUAGE_ORDER))
        return sorted(entries.values(), key=lambda e: (e["date"], e["time"], e["title"].lower(), e["season"], e["episode"]))
