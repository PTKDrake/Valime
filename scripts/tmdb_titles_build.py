"""Bundle TMDB's translated titles, synopses and trailers for every show in the id-map.

The app shows a show's name, synopsis and trailer in the interface's language from TMDB's
community translations. Looked up on the device, a name arrives a moment after its card does, and
only for people who set a TMDB key. This asks TMDB once, here, for every show
`app/src/main/assets/id-map.json` already ties to TMDB, and writes two assets:

* `tmdb-titles.json` — the English, Vietnamese and Spanish name of each series, small enough to
  read at startup so every card is drawn in the right language on its first frame.
* `tmdb-details.json` — the Vietnamese and Spanish synopsis and trailer for each AniList entry,
  read the first time a page wants one.

TMDB translates whole series, so a later season is not given its series' synopsis: an entry the
id-map places in TheTVDB season 2 or later gets TMDB's season of that number, and specials (season
0) get nothing. TMDB numbers anime seasons the way TheTVDB does almost everywhere; where it does not
the season simply has no translation and the app keeps AniList's English text.

One request per series (`append_to_response=translations,videos`) and one per later season, sixteen
at a time, which keeps well inside TMDB's rate limit. Every answer is kept under
`app/build/tmdb-titles/raw/`, so an interrupted run resumes where it stopped and a rerun only asks
about what is new; pass --refresh to ask again about everything.

Data from TMDB (https://www.themoviedb.org) — this product uses the TMDB API but is not endorsed or
certified by TMDB.

Usage:

    python3 scripts/tmdb_titles_build.py              # token from TMDB_READ_TOKEN or ~/.gradle/gradle.properties
    python3 scripts/tmdb_titles_build.py --limit 50   # a quick sample, nothing else changes
"""
from __future__ import annotations

import argparse
import collections
import concurrent.futures
import datetime
import json
import os
import pathlib
import threading
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
RAW = ROOT / "app" / "build" / "tmdb-titles" / "raw"
API = "https://api.themoviedb.org/3"
USER_AGENT = "valime-tmdb-titles/1.0"

# The interface languages; the region whose translation wins when TMDB has several.
LANGUAGES = {"vi": "VN", "es": "ES"}
WORKERS = 16


def read_token() -> str:
    token = os.environ.get("TMDB_READ_TOKEN", "").strip()
    if token:
        return token
    props = pathlib.Path.home() / ".gradle" / "gradle.properties"
    if props.is_file():
        for line in props.read_text(encoding="utf-8").splitlines():
            key, _, value = line.partition("=")
            if key.strip() == "tmdbReadToken" and value.strip():
                return value.strip()
    raise SystemExit("No TMDB token: set TMDB_READ_TOKEN or tmdbReadToken in ~/.gradle/gradle.properties")


class Tmdb:
    def __init__(self, token: str):
        self.token = token
        self.pause_until = 0.0
        self.lock = threading.Lock()

    def get(self, path: str) -> dict | None:
        for attempt in range(6):
            with self.lock:
                wait = self.pause_until - time.time()
            if wait > 0:
                time.sleep(wait)
            request = urllib.request.Request(
                API + path,
                headers={
                    "Authorization": f"Bearer {self.token}",
                    "Accept": "application/json",
                    "User-Agent": USER_AGENT,
                },
            )
            try:
                with urllib.request.urlopen(request, timeout=30) as response:
                    return json.loads(response.read().decode("utf-8"))
            except urllib.error.HTTPError as error:
                if error.code == 404:
                    return None
                if error.code == 429:
                    retry = float(error.headers.get("Retry-After") or 2)
                    with self.lock:
                        self.pause_until = max(self.pause_until, time.time() + retry)
                    continue
                if error.code >= 500:
                    time.sleep(1 + attempt)
                    continue
                raise
            except (urllib.error.URLError, TimeoutError):
                time.sleep(1 + attempt)
        raise RuntimeError(f"TMDB kept failing for {path}")


def trim(raw: dict | None) -> dict:
    """Only what the assets are built from, so the resume cache stays small."""
    if raw is None:
        return {"missing": True}
    translations = [
        {
            "l": t.get("iso_639_1", ""),
            "r": t.get("iso_3166_1", ""),
            "n": ((t.get("data") or {}).get("name") or (t.get("data") or {}).get("title") or "").strip(),
            "o": ((t.get("data") or {}).get("overview") or "").strip(),
        }
        for t in (raw.get("translations") or {}).get("translations", [])
    ]
    videos = [
        {
            "l": v.get("iso_639_1", ""),
            "k": v.get("key", ""),
            "s": v.get("site", ""),
            "t": v.get("type", ""),
            "of": bool(v.get("official")),
            "at": v.get("published_at", ""),
        }
        for v in (raw.get("videos") or {}).get("results", [])
    ]
    return {"name": raw.get("name") or raw.get("title") or "", "tr": translations, "v": videos}


def pick(translations: list[dict], language: str, field: str) -> str | None:
    home = LANGUAGES.get(language)
    candidates = [t for t in translations if t["l"] == language and t[field]]
    candidates.sort(key=lambda t: 0 if t["r"] == home else 1)
    return candidates[0][field] if candidates else None


def pick_trailer(videos: list[dict], language: str) -> str | None:
    """The language's own trailer: official first, a trailer before a teaser, the earliest — a
    series' later trailers belong to its later seasons, which have their own entries."""
    usable = [
        v for v in videos
        if v["l"] == language and v["s"] == "YouTube" and v["k"] and v["t"] in ("Trailer", "Teaser")
    ]
    usable.sort(key=lambda v: (not v["of"], v["t"] != "Trailer", v["at"] or "9999"))
    return usable[0]["k"] if usable else None


SERIES_FORMATS = {"tv": {"TV", "TV_SHORT", "ONA"}, "movie": {"MOVIE"}}


def anilist_formats(ids: list[int]) -> dict[int, str]:
    """AniList's format for each id, cached beside the TMDB answers."""
    cache_file = RAW / "anilist-formats.json"
    known = {int(k): v for k, v in json.loads(cache_file.read_text()).items()} if cache_file.is_file() else {}
    missing = sorted(set(ids) - set(known))
    query = "query($ids:[Int]){Page(perPage:50){media(id_in:$ids,type:ANIME){id format}}}"
    for start in range(0, len(missing), 50):
        batch = missing[start : start + 50]
        request = urllib.request.Request(
            "https://graphql.anilist.co",
            json.dumps({"query": query, "variables": {"ids": batch}}).encode(),
            {"Content-Type": "application/json", "Accept": "application/json", "User-Agent": USER_AGENT},
        )
        for attempt in range(5):
            try:
                with urllib.request.urlopen(request, timeout=30) as response:
                    media = json.loads(response.read().decode("utf-8"))["data"]["Page"]["media"]
                break
            except urllib.error.HTTPError as error:
                if error.code != 429 or attempt == 4:
                    raise
                time.sleep(int(error.headers.get("Retry-After") or 60))
        for item in media:
            known[item["id"]] = item.get("format") or ""
        for missing_id in batch:
            known.setdefault(missing_id, "")
        time.sleep(1)
    cache_file.write_text(json.dumps(known))
    return known


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--limit", type=int, default=0, help="only the first N series, without writing assets")
    parser.add_argument("--refresh", action="store_true", help="ask TMDB again about everything")
    args = parser.parse_args()

    id_map = json.loads((ASSETS / "id-map.json").read_text(encoding="utf-8"))
    entries = {
        int(anilist): (entry["tmdb_type"], int(entry["tmdb"]), entry.get("tvdb_season"))
        for anilist, entry in id_map.items()
        if entry.get("tmdb") and entry.get("tmdb_type") in ("tv", "movie")
    }
    series = sorted({(kind, tmdb) for kind, tmdb, _ in entries.values()})
    # Which AniList entries could be each TMDB record's own (unplaced, or its season 1): an unplaced
    # entry whose record another of them claims is a film or special of that series, not the series.
    owners = collections.defaultdict(set)
    for anilist_id, (kind, tmdb, season) in entries.items():
        if season in (None, 1):
            owners[(kind, tmdb)].add(anilist_id)

    # Where several could be, AniList's format settles it: the series is the TV (or film) entry,
    # not the specials, recaps and OVAs filed beside it.
    contested = sorted({i for claimants in owners.values() if len(claimants) > 1 for i in claimants})
    RAW.mkdir(parents=True, exist_ok=True)
    formats = anilist_formats(contested) if contested and not args.limit else {}

    def not_the_series(anilist_id: int, kind: str, tmdb_id: int) -> bool:
        """An entry with no season of its own whose TMDB record is some other entry's series."""
        if not (owners[(kind, tmdb_id)] - {anilist_id}):
            return False
        return formats.get(anilist_id) not in SERIES_FORMATS[kind]
    seasons = sorted({
        (tmdb, season) for kind, tmdb, season in entries.values()
        if kind == "tv" and isinstance(season, int) and season >= 2
    })
    if args.limit:
        series = series[: args.limit]
        keep = {tmdb for kind, tmdb in series if kind == "tv"}
        seasons = [s for s in seasons if s[0] in keep]

    RAW.mkdir(parents=True, exist_ok=True)
    tmdb = Tmdb(read_token())
    jobs = [(f"{kind}-{tid}", f"/{kind}/{tid}") for kind, tid in series] + [
        (f"tv-{tid}-s{n}", f"/tv/{tid}/season/{n}") for tid, n in seasons
    ]
    todo = [(key, path) for key, path in jobs if args.refresh or not (RAW / f"{key}.json").is_file()]
    print(f"{len(series)} series, {len(seasons)} later seasons; {len(todo)} to ask TMDB about")

    done = 0
    done_lock = threading.Lock()

    def fetch(job: tuple[str, str]) -> None:
        nonlocal done
        key, path = job
        query = "append_to_response=translations,videos&include_video_language=" + ",".join(LANGUAGES)
        data = trim(tmdb.get(f"{path}?{query}"))
        (RAW / f"{key}.json").write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
        with done_lock:
            done += 1
            if done % 250 == 0:
                print(f"  {done}/{len(todo)}", flush=True)

    with concurrent.futures.ThreadPoolExecutor(WORKERS) as pool:
        for future in concurrent.futures.as_completed([pool.submit(fetch, job) for job in todo]):
            future.result()

    def raw(key: str) -> dict:
        path = RAW / f"{key}.json"
        return json.loads(path.read_text(encoding="utf-8")) if path.is_file() else {"missing": True}

    if args.limit:
        print("Sample fetched; assets left as they are (drop --limit to write them).")
        return

    # Names: one record per series, AniList ids pointing at it.
    title_index: dict[tuple[str, int], int] = {}
    title_records: list[dict] = []
    title_ids: dict[str, int] = {}
    # Synopses and trailers: one record per distinct answer, AniList ids pointing at it.
    detail_index: dict[str, int] = {}
    detail_records: list[dict] = []
    detail_ids: dict[str, int] = {}

    for anilist, (kind, tid, season) in sorted(entries.items()):
        base = raw(f"{kind}-{tid}")
        if base.get("missing"):
            continue
        names = {lang: pick(base["tr"], lang, "n") for lang in LANGUAGES}
        names = {lang: name for lang, name in names.items() if name}
        # A special or film the map files under season 0 is not its series: the series' name is not its own.
        if names and season != 0 and not (season is None and not_the_series(anilist, kind, tid)):
            record_key = (kind, tid)
            if record_key not in title_index:
                english = pick(base["tr"], "en", "n") or base["name"]
                title_index[record_key] = len(title_records)
                title_records.append({"en": english, **names})
            title_ids[str(anilist)] = title_index[record_key]

        if kind == "tv" and isinstance(season, int) and season >= 2:
            source = raw(f"tv-{tid}-s{season}")
        elif kind == "tv" and season == 0:
            continue
        elif season is None and not_the_series(anilist, kind, tid):
            continue
        else:
            source = base
        if source.get("missing"):
            continue
        detail = {}
        overviews = {lang: pick(source["tr"], lang, "o") for lang in LANGUAGES}
        overviews = {lang: text for lang, text in overviews.items() if text}
        trailers = {lang: pick_trailer(source["v"], lang) for lang in LANGUAGES}
        trailers = {lang: key for lang, key in trailers.items() if key}
        if overviews:
            detail["o"] = overviews
        if trailers:
            detail["t"] = trailers
        if not detail:
            continue
        signature = json.dumps(detail, ensure_ascii=False, sort_keys=True)
        if signature not in detail_index:
            detail_index[signature] = len(detail_records)
            detail_records.append(detail)
        detail_ids[str(anilist)] = detail_index[signature]

    stamp = datetime.date.today().isoformat()
    note = "Data from TMDB (themoviedb.org); not endorsed or certified by TMDB."
    titles = {"v": 1, "generated": stamp, "source": note, "series": title_records, "ids": title_ids}
    details = {"v": 1, "generated": stamp, "source": note, "details": detail_records, "ids": detail_ids}
    for name, payload in (("tmdb-titles.json", titles), ("tmdb-details.json", details)):
        target = ASSETS / name
        target.write_text(json.dumps(payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        print(f"{name}: {target.stat().st_size // 1024} KB")
    print(f"names for {len(title_ids)} entries, synopsis/trailer for {len(detail_ids)} entries")


if __name__ == "__main__":
    main()
