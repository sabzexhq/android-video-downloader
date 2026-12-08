# Resolver APIs — Free Video/Photo Downloader

Researched 2026-12-08 (all candidates checked live that day).
Constraints: **$0 spent, no accounts** — so any candidate that needs a key, signup, or paid tier is demoted no matter how good it is.
Correction applied: **AllDL is one candidate among several, not the definite default.** It wins the ranking below on its own merits, and every other candidate is a fallback in order.

## Ranked comparison

| Rank | Candidate | Platforms | Quality / format options | Rate limits | Stability / reliability | Auth |
|---|---|---|---|---|---|---|
| **🥇 1 — PRIMARY** | **AllDL (freeapi.pro)** | **15**: YouTube, TikTok (no watermark), Instagram Reels, Facebook, X/Twitter, Reddit (audio merged), Snapchat, SoundCloud, CapCut, SnackVideo, Douyin, MediaFire, Google Drive, Kuaishou, Pinterest | `qualities[]` array per video (e.g. 720p), `videoUrl` (MP4) + `audioUrl` (MP3) when available, thumbnail, title | **Fair use only — no published numbers**; "no limits for fair use", bulk automation must respect fair-use limits | Single-operator free service, no SLA, no status page found; live and documented as of Dec 8, 2026; links are direct CDN URLs, fetch promptly | **None — no key, no signup** |
| 2 | **btch-downloader** (shared backend `backend1.tioo.eu.org`, via `aio`) | **17–19**: TikTok, Instagram, YouTube, X, Facebook, Douyin, Xiaohongshu, SnackVideo, CapCut, Pinterest, MediaFire, Google Drive, SoundCloud, Spotify, Threads, Kuaishou, Cocofun (+ YouTube search) | Per-platform functions return direct URLs; quality varies by platform, no unified quality picker; audio via Spotify/SoundCloud paths | **No published limits**; backend handles its own anti-bot measures; "no rate limiting and no quota" claimed for the sibling Worker, but the shared backend is easy to overload | **Weakest link: undocumented third-party backend** with no SLA, no owner agreement, no status page; `aio` and `mediafire` marked unmaintained in the SDK; the operator can cut it off without notice | **None for the shared backend** — but note the sibling `dl.engdawood.com` Worker **requires an operator-issued `X-API-Key`** (fails closed 503 without one), so do not confuse the two |
| 3 | **Cobalt (self-hosted)** | **20+ on a self-hosted instance**: YouTube, TikTok, Instagram, Facebook, X, Reddit, Vimeo, Dailymotion, Twitch clips, SoundCloud, Pinterest, Snapchat, Tumblr, Bluesky, Bilibili, Streamable, VK, Rutube, Loom, OK.ru (Xiaohongshu support removed Mar 2026) | **Best in class**: video 144p–4320p, codec choice (h264/av1/vp9), container (mp4/webm/mkv), audio up to 320 kbps (MP3/OGG/WAV/Opus), subtitles, dubs, filename styles | You configure it; API returns standard `RateLimit-*` headers | **Most mature and actively maintained** (API 11.7.1, 39.7k+ GitHub stars); but **you own uptime, updates, and IP blocks** — datacenter IPs get bot-checked by YouTube/TikTok; needs a host | Per-instance (optional API key / Turnstile); **the public `api.cobalt.tools` is NOT usable** — bot protection, "not intended for other projects without explicit permission", and **YouTube is disabled on the main instance** |
| 4 | **Self-hosted yt-dlp wrapper** (FastAPI/MeTube/`youtube-dl-server`/Docker `difyz9/yt-dlp-api`) | **1800+ sites** via yt-dlp — widest coverage by far | Full yt-dlp format selection (any resolution/codec, audio extraction, playlists, subtitles) | You configure it | **Highest maintenance**: yt-dlp shipped ~20 releases in the year to Aug 2026 tracking platform player changes; same datacenter-IP blocking problem as Cobalt; free-tier hosts (Render) sleep/cold-start; weekly image rebuilds needed | None (your own server) |
| 5 — last resort | **Keyed freemium APIs** (DLT API, AllAPI.io, SaveDock, Video Download API) | 4–450+ depending on vendor | Good (quality/format selection on paid tiers; free tiers often best-quality-only) | **Hard caps**: DLT 100 req/mo, AllAPI.io 400 credits/mo @ 2 req/s, SaveDock 2/day free, Video Download API 10 min/30 days | Commercial vendors with dashboards and SLAs — reliable, but the free tier is a trial, not a backend | **API key + account required** — violates the no-accounts constraint; only usable if the constraint is relaxed later |

## Recommended primary

**🥇 AllDL (`GET https://freeapi.pro/api/alldl?url=<encoded>`) — one-line reason: it is the only candidate that is simultaneously keyless, account-free, publicly documented, live, covers YouTube plus all the major social platforms, and returns quality variants plus a separate MP3 audio link in a single GET.**

Fallback order at runtime: AllDL → btch-downloader `aio` → keyed freemium (only if a key is ever provisioned) → own hosted backend. **Cobalt self-hosted is the recommended long-term primary** if/when a free host is provisioned, because it beats AllDL on quality control, transparency, and maintenance — but it cannot be the day-one primary since it needs a server the app does not have yet.

---

## 1. AllDL — freeapi.pro (PRIMARY)

- **Endpoint:** `GET https://freeapi.pro/api/alldl?url=<URL-encoded video URL>` — no headers, no key.
- **Response:** `{ "success": true, "mediaInfo": { "title", "platform", "videoUrl", "audioUrl?", "thumbnail", "qualities": [{ "quality": "720p", "url" }] } }` — resolve, then hand the chosen URL to the WorkManager downloader (§4 of `stack.md`); never persist the links, they are short-lived CDN URLs.
- **Platforms (15):** YouTube (+ Shorts via youtu.be), TikTok no-watermark, Instagram Reels, Facebook (+ Reels), X/Twitter (multiple qualities), Reddit (audio merged into one MP4 — Reddit serves A/V separately), Snapchat, SoundCloud (MP3), CapCut no-watermark, SnackVideo, Douyin (HD), MediaFire, Google Drive, Kuaishou, Pinterest (images + video, full quality).
- **Limits:** no numeric quota published — "fair use applies for automated requests", "no limits for fair use". In practice: keep concurrency low (one resolution at a time), back off on 429/5xx, and treat repeated failures as a signal to fall through to btch.
- **Terms:** personal use only; only download content you have the right to download; no commercial redistribution. The site states it stores no submitted URLs and collects no personal data.
- **Weaknesses:** single-operator service with no SLA/status page; quality list granularity is undocumented (depends on platform); if the operator adds a key or shuts down, the app must already have the fallback chain wired.
- **Integration note:** one Retrofit `@GET("api/alldl")` with `@Query("url")`, base URL `https://freeapi.pro/`; map `qualities[]` to the quality picker, default to the highest ≤720p (matches the app's 720p-first rule) or "best" for audio via `audioUrl`.

Source: [AllDL page + API docs, fetched live Dec 8, 2026](https://freeapi.pro/alldl) · [FreeAPI docs](https://freeapi.pro/docs)

## 2. btch-downloader — shared backend (FALLBACK 1)

- **What it is:** an MIT-licensed client SDK (npm / PyPI `btch-downloader` 6.0.38, Jun 2026) whose per-platform functions (`ttdl`, `igdl`, `youtube`, `fbdown`, `twitter`, `aio`, …) call a shared backend at `backend1.tioo.eu.org`. The app would call that backend's endpoints directly (the SDK is JS/Python, not usable from Kotlin — re-implement the HTTP calls).
- **Platforms (17–19):** the broadest keyless list — everything AllDL has, plus **Xiaohongshu, Spotify, Threads, Cocofun**, and YouTube search. Photos are returned for TikTok slideshows / Instagram carousels.
- **Quality/formats:** no unified quality picker; each platform function returns whatever direct URLs the backend resolves. No documented `qualities[]` array like AllDL.
- **Limits:** none published; the backend applies its own anti-bot handling. The sibling Cloudflare Worker (`dl.engdawood.com`, same project family) states "no per-key quota or rate limiting yet" but also warns shared backends overload easily.
- **Why not primary:** the backend is undocumented, has no SLA, no owner agreement, and no status page; two functions (`aio`, `mediafire`) are already marked unmaintained in the SDK. It is a dependency on a stranger's server with no notice if it disappears. Also note the trap: `dl.engdawood.com` (the Telegram bot's own API, documented at `/docs`) **requires an operator-issued `X-API-Key` and fails closed with 503 when unset** — that is a different deployment from the open `backend1.tioo.eu.org` backend and is **not** usable without asking the operator for a key.
- **Use as:** runtime fallback #1 when AllDL returns `success: false` / 5xx / timeout. Same response handling: take direct media URLs, download with WorkManager + OkHttp.

Sources: [btch-downloader PyPI](https://pypi.org/project/btch-downloader/) · [API reference (DeepWiki)](https://deepwiki.com/hostinger-bot/btch-downloader/4-api-reference) · [dl.engdawood.com/docs (fetched live Dec 8, 2026)](https://dl.engdawood.com/docs)

## 3. Cobalt, self-hosted (FALLBACK 2 / long-term primary)

- **What it is:** open-source media downloader (AGPL-3.0 API, ~39.7k stars), Node.js + FFmpeg + YouTube.js. `POST /` with `{ url, videoQuality, audioFormat, audioBitrate, youtubeVideoCodec, … }` returns a tunnel/redirect/picker response; standard `RateLimit-*` headers on all endpoints.
- **Quality/formats:** the best of any candidate — video 144p–4320p, h264/av1/vp9, mp4/webm/mkv, audio 8–320 kbps in MP3/OGG/WAV/Opus, subtitles, YouTube dubs, 4 filename styles, photo/GIF support (Instagram, Pinterest, TikTok slideshows).
- **Why not primary today:** the public instance cannot be used — its own API docs say hosted instances "use bot protection and are not intended to be used in other projects without explicit permission", and **YouTube is disabled on cobalt.tools** (platform restrictions + maintenance cost). Self-hosting is the only sanctioned path: Docker image `ghcr.io/imputnet/cobalt:11`, single container, no DB. That needs a host — Railway Hobby is ~$2–5/mo (breaks $0), free-tier hosts exist but with sleep/cold-start and datacenter-IP bot-checks from YouTube/TikTok. The existing VM could host it at $0 marginal cost, but then the app needs a public URL for it (domain/tunnel), which is a separate provisioning decision.
- **Use as:** the strategic fallback — provision a self-hosted instance when the app outgrows free third-party resolvers, then promote it to primary and keep AllDL/btch as runtime fallbacks.

Sources: [Cobalt API docs](https://raw.githubusercontent.com/imputnet/cobalt/main/docs/api.md) · [Why you can't point your app at api.cobalt.tools](https://ytdlp.org/guides/yt-dlp-vs-cobalt) · [Cobalt overview](https://www.ithub.directory/media-downloaders/cobalt)

## 4. Self-hosted yt-dlp wrapper (FALLBACK 3)

- **What it is:** yt-dlp (the extraction engine behind most downloaders) wrapped in a tiny HTTP API you run yourself — e.g. FastAPI + `YoutubeDL.extract_info()`, MeTube (web UI + REST), `nbr23/youtube-dl-server`, or Docker `difyz9/yt-dlp-api` (weekly auto-rebuilds to track yt-dlp releases, async tasks, SQLite job store).
- **Platforms:** 1800+ sites — anything yt-dlp supports, including niche platforms none of the above cover.
- **Quality/formats:** full yt-dlp format strings — any resolution, codec, audio-only, playlists, subtitles, thumbnails.
- **Why last among self-hosted:** the highest maintenance burden (yt-dlp shipped ~20 stable releases in the year to Aug 2026, in bursts tracking platform player changes — you must update the week a platform changes, not when convenient), plus the same datacenter-IP blocking as Cobalt, plus you must build the queue, concurrency ceiling, disk cleanup, and auth yourself. Only worth it if Cobalt's 20+ services are insufficient.
- **Use as:** fallback if a platform is unsupported everywhere else; or the base for a fully-owned backend if Cobalt is ever unsuitable.

Sources: [yt-dlp as an API, hosted vs self-hosted](https://www.charj.it/blog/yt-dlp-api-hosted) · [difyz9/yt-dlp-api Docker image](https://hub.docker.com/r/difyz9/yt-dlp-api)

## 5. Keyed freemium APIs (LAST RESORT)

| Vendor | Free tier | Why last |
|---|---|---|
| DLT API (`dltapi.cc.cd`) | 100 req/mo, no card | API key + account required; 100/mo is ~3/day — unusable as a real backend |
| AllAPI.io | 400 credits/mo @ 2 req/s, no card | Key + account required; 450+ platforms but the quota is a trial |
| SaveDock | 2 downloads/day, no key (MCP/REST) | No key for 2/day, but key + paid plan beyond that; account + email to get a key |
| Video Download API | 10 min / 30 days, no card | Per-minute billing, free tier is best-quality-only, account required |

These are only relevant if the no-accounts constraint is relaxed later. Their value is reliability/SLA, not price.

Sources: [DLT API](https://dltapi.cc.cd/) · [AllAPI.io pricing](https://allapi.io/pricing.html) · [SaveDock MCP server](https://savedock.pro/mcp-server/)

---

## Resolver fallback chain (for the app)

```
User pastes URL
  → 1. AllDL          GET freeapi.pro/api/alldl?url=…        (no key)
  → 2. btch aio       backend1.tioo.eu.org (no key)           (on AllDL failure/timeout)
  → 3. Cobalt (self-hosted, if provisioned)                    (on both failing)
  → 4. yt-dlp wrapper (self-hosted, if provisioned)            (platform unsupported elsewhere)
  → 5. Keyed API (only if a key is ever provisioned)
  → Show error: "Couldn't resolve this link — try again or another link"
```

Rules: try resolvers **sequentially, not in parallel** (don't burn two free backends per URL); cache nothing except the resolved direct URL for the in-flight download; treat any 429 as "back off + fall through", never hammer; log resolver + latency + failure reason to Sentry as a breadcrumb so a dead primary is visible in crash-free metrics, not just in user complaints.

## Risks / open items

1. **AllDL has no SLA** — the primary can vanish or add a key with no notice; the fallback chain must be implemented from day one, not after the first outage.
2. **AllDL terms say "personal use only"** — a Play Store app redistributing downloads at scale may exceed what the operator intends; monitor for a terms/rate-limit change and be ready to promote self-hosted Cobalt.
3. **YouTube is the fragile platform everywhere** — disabled on cobalt.tools, bot-checked on datacenter IPs for self-hosted, and dependent on AllDL/btch keeping their extractors current. YouTube failures should fall through the chain, not surface as a generic error.
4. **btch backend is undocumented** — its endpoints must be reverse-engineered from the SDK source at build time and re-verified before relying on it; pin the exact request/response shapes in the implementation doc.
5. **Play policy** — downloading from some platforms violates their ToS and can get the listing removed; the resolver choice does not change that risk.
