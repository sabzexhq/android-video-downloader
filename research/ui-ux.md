# UI/UX Design Spec — Android Video/Photo Downloader App

**Date:** 2026-12-08
**Status:** Research / design spec (no code yet, $0 spent)
**Design priority:** The user said good design is the top priority — «طراحی خوب این خیلی مهمه».
**Branding rule:** The app is NOT SABZEX-branded (SABZEX is only for the shop). Neutral product name below.
**Stack assumed:** Jetpack Compose + Material 3 Expressive (May 2025, current in 2026), min SDK 26 / target SDK 35.

## Research basis (2025–2026)

Modern downloader apps surveyed: **Seal** (clean, minimal, Material You, ad-free — the closest model), **YTDLnis** (power-user Material 3, dynamic theming, quality ladder + trimmer), **MediaGrabber** (2026, Material 3 + Liquid Glass), **SnapTube / VidMate / Videoder** (paste-link → quality picker → queue; simple but cluttered/ads-heavy — what NOT to copy), **SnapGrab** (Flutter Material 3, paste → formats → download), **NewPipe** (privacy-first minimalism). Design direction taken from the clean/minimal end (Seal, YTDLnis, Cobalt-style web minimalism), not from ad-heavy clones.

Material 3 Expressive (2025) key tokens used here: shape scale (medium 12dp, large 20dp, XL 32dp, XXL 48dp for modal sheets), spring-based motion, larger touch targets, expressive typography, dynamic color optional on Android 12+.

---

## 1. App identity

| Item | Decision |
|---|---|
| App name (FA) | **دانلودر ویدیو** (Video Downloader) — neutral, searchable, no SABZEX branding |
| App name (EN) | Video Downloader |
| Package suggestion | `app.videodownloader` (finalize at build time) |
| Icon | Rounded-square (adaptive icon), green gradient tile + white down-arrow into a tray; monochrome variant for themed icons |
| Tagline (FA) | «هر ویدیو و عکسی، با یک لمس» (Any video or photo, with one tap) |

## 2. Information architecture / navigation

Bottom navigation bar (Material 3 `NavigationBar`, 80dp, 3 destinations — max 3 keeps it clean):

1. **خانه** (Home) — paste link, resolve, download. The core flow lives here.
2. **دانلودها** (Downloads) — active queue + history in one screen, tabbed or sectioned.
3. **تنظیمات** (Settings) — theme, language, download folder, quality defaults, about.

No drawer, no extra tabs. Share intent (`ACTION_SEND` text/plain) opens Home pre-filled with the shared URL. Clipboard auto-detect: on resume, if clipboard holds a URL from a supported platform, show a one-tap chip «لینک یافت شد — چسباندن؟» (Link found — paste?).

## 3. Core flow

```
Paste / Share link
  → Validate URL (inline, no blocking dialog)
  → Platform detected (chip with platform name + favicon-ish glyph)
  → Resolve (skeleton card, ~1–3 s)
  → Preview card: thumbnail 16:9, title, author, duration, platform
  → Quality picker (modal bottom sheet)
  → Download starts → progress card + notification
  → Done → success state in history, thumbnail, open/share actions
```

One-tap path: if the user has a default quality set in Settings, the primary button becomes «دانلود سریع» (Quick download) and skips the picker; long-press / «کیفیت…» opens the picker.

---

## 4. Screens

### 4.1 Home (خانه)

**Layout (top → bottom):**
- Top app bar (large, collapses on scroll): app name + small logo mark; trailing icon buttons: search-in-history? No — keep it minimal: settings gear only on this screen is redundant (bottom nav has it); trailing action = «پاک کردن» (clear) for the input, appears only when text present.
- Hero card (tonal container, primary-container bg, 20dp radius): short headline «لینک را بچسبانید» + subline «از یوتیوب، اینستاگرام، تیک‌تاک، ایکس و …».
- URL field: `OutlinedTextField`, full width, 56dp, rounded 16dp, leading link icon, trailing paste button (icon) + clear (×) when non-empty. Supports paste + auto-detect.
- Primary CTA: Filled button, full width, 56dp, label «دریافت لینک» (Fetch link). Disabled until a valid-looking URL is present; enabled state animates in (spring).
- Below: «پلتفرم‌های پشتیبانی‌شده» (Supported platforms) — horizontal chip row (YouTube, Instagram, TikTok, X, Facebook, Pinterest…) with monochrome platform glyphs. Tapping a chip does nothing except show a hint; it's informational, not navigation.
- Recent preview area: after a successful resolve, the preview card (see 4.2) appears here inline, pushing content down.
- Empty state (first launch): centered illustration (simple line-art download arrow in a circle, primary color, no stock photo), headline «هنوز چیزی دانلود نکرده‌اید», body «لینک یک ویدیو یا عکس را بچسبانید تا شروع کنیم», CTA «چسباندن لینک» (Paste link).

**States:**
- *Empty:* as above.
- *Typing:* field shows validation inline — green check + platform name when recognized; red helper text «این لینک پشتیبانی نمی‌شود» (This link isn't supported) for unknown hosts.
- *Loading (resolving):* CTA becomes loading (circular indicator inside button, label «در حال بررسی…»); preview area shows skeleton card (shimmer on thumbnail + 2 text lines).
- *Error:* inline error card (error-container bg, 16dp radius) with icon + message + «تلاش دوباره» (Retry) text button. No full-screen error, no toast-only. Error copy distinguishes: unsupported link / private or removed content / no internet / server busy.
- *Success:* preview card appears (4.2).

**Interactions:** paste button, keyboard «done» triggers fetch, pull of shared link auto-fills + auto-fetches (with a 300ms delay so the user sees it), haptic tick on fetch start, snackbar on clipboard link detected.

### 4.2 Preview card (after resolve)

- Card: elevated (level 1), 20dp radius, full width.
- Thumbnail: 16:9, 16dp radius inside card, with duration badge (bottom-end corner, black 60% scrim, white 12sp label) and platform badge (top-start corner, small chip).
- Title: 2 lines max, ellipsis, titleMedium, Vazirmatn Medium.
- Meta row: author • duration • size estimate (if known) — bodySmall, on-surface-variant.
- Action row: [دانلود] filled button (primary) + [کیفیت…] outlined button (opens picker) + overflow menu (⋮) with «کپی لینک» / «باز کردن در مرورگر».
- Photo content: if the resolved item is a photo/carousel, thumbnail is square-ish (4:5 or 1:1), badge says «عکس» (Photo), and the picker lists image resolutions instead of video qualities.
- Playlist/multiple items: if a post has several photos/videos, show a small «+N» badge on the thumbnail and the picker becomes a multi-select list (checkbox per item, «دانلود همه» button).

### 4.3 Quality picker (modal bottom sheet)

- **Component:** Material 3 `ModalBottomSheet`, top corners 48dp (M3 Expressive XXL), drag handle, scrim 32% black.
- **Header:** thumbnail mini (56dp rounded) + title (1 line) + «انتخاب کیفیت» (Choose quality).
- **Sections:**
  - «ویدیو» (Video): radio list, each row = quality label (e.g. «1080p Full HD»), file size, format (MP4), estimated label («بهترین»). Recommended row pre-selected and marked with a «پیشنهادی» chip. Rows 56dp, full-width ripple, radio at the end (in RTL: radio at the leading/start side — i.e. right in RTL).
  - «فقط صدا» (Audio only): rows «MP3 — 320kbps», «M4A — 128kbps», with music-note icon.
  - «عکس» (Photo, when applicable): «اصلی», «بزرگ», «متوسط» with dimensions.
- **Footer:** sticky bottom bar inside sheet: total size summary + Filled button «دانلود» (Download) full width. Sheet is scrollable; footer pinned.
- **States:** loading → skeleton rows; error → «کیفیتی یافت نشد» + retry; no-audio note if a video has no audio track («بدون صدا»).
- **Interaction:** drag to dismiss, tap outside to dismiss, selection updates footer size live, double-tap a row = select + start download immediately.

### 4.4 Downloads (دانلودها)

Two sections in one scroll, or two tabs — **decision: one screen, segmented button (فعال / تکمیل‌شده)** at top; segmented control is cleaner than tabs for 2 options.

**Active (فعال) section:**
- Each job is a card (filled tonal, 16dp radius): thumbnail 64dp (rounded 12dp) at start, title 1 line, status line («۱۲٫۴ مگابایت از ۴۸ مگابایت — ۲٫۱ مگابایت/ثانیه — ۱۶ ثانیه مانده»), LinearProgressIndicator (4dp, rounded ends, primary) + percent label at end.
- Controls per job: pause/resume icon button, cancel (×) icon button. Long-press a job → context actions.
- Global header when jobs active: «۲ دانلود فعال — توقف همه / لغو همه» (Pause all / Cancel all) text buttons.
- Empty active state: «دانلودی در حال انجام نیست» + button «رفتن به خانه».

**Completed / History (تکمیل‌شده) section:**
- List of downloaded items, newest first, grouped by date («امروز», «دیروز», «۷ آبان» — relative headers, sticky).
- Row: thumbnail 64dp, title (2 lines), meta (platform • size • date • quality badge like «1080p»), trailing overflow (⋮).
- **Swipe actions:** swipe right (in RTL: swipe toward the end side) → «باز کردن» (Open, green); swipe left → «حذف» (Delete, red) with undo snackbar («حذف شد — بازگشت»). Also long-press → multi-select mode (top bar changes to selection mode with count + share/delete icons).
- Tap row → opens file in system viewer/player (or in-app viewer in v2).
- Overflow menu: باز کردن، اشتراک‌گذاری، جزئیات (size, format, source URL, date)، حذف.
- Search: top search field (filters by title) — appears when history > 10 items.
- Empty history state: illustration + «هنوز دانلودی ندارید» + «اولین دانلود» button → Home.

**Notifications:** foreground-service notification per active batch: title = file name, progress bar, pause/cancel actions; on completion, a summary notification «دانلود کامل شد» with Open action. Notification channel: «دانلودها».

### 4.5 Detail / file view (from history tap — v1: system viewer; in-app viewer v2)

- v1: tap opens the file with the system app (video player / gallery). «جزئیات» dialog shows: thumbnail, title, platform, quality, size, format, date, source URL (copyable), path.
- v2 (noted, not built now): in-app player with ExoPlayer, scrub bar, PiP.

### 4.6 Settings (تنظیمات)

Grouped `ListItem` rows (Material 3, 56dp rows, dividers between groups):

- **ظاهر (Appearance):** تم (Theme) — «سیستم / روشن / تیره» (System / Light / Dark) radio dialog; «رنگ پویا» (Dynamic color, Android 12+) switch; زبان (Language) — «فارسی / English».
- **دانلود (Downloads):** پوشه ذخیره (Save folder) — SAF picker row showing current path; کیفیت پیش‌فرض (Default quality) — «بهترین / 1080p / 720p / فقط صدا»; «فقط با وای‌فای دانلود کن» (Wi-Fi only) switch; «دانلود سریع بدون انتخاب کیفیت» (Quick download) switch.
- **درباره (About):** نسخه (Version), «حریم خصوصی» (Privacy — short note: links are resolved on-device/server, no account, no tracking), «بازخورد» (Feedback → opens share/email).
- Row pattern: icon (24dp, start) + title + summary + trailing control (switch / chevron / value text).

### 4.7 First-run / onboarding (3 pages max, skippable)

1. «لینک را بچسبانید» — paste any link.
2. «کیفیت را انتخاب کنید» — pick video, audio or photo.
3. «در گالری شما ذخیره می‌شود» — files go to Downloads / gallery.
- Dots indicator + «رد کردن» (Skip) top-end + «شروع» (Start) on last page. Shown once. Keep it to 3 pages, no account, no permissions begging (storage permission requested only at first download, with rationale inline).

---

## 5. Design tokens

### 5.1 Color — green Material 3 palette (light + dark)

Seed/brand green chosen for freshness + distinctness from YouTube-red/TikTok-black: **#1B9E5B** (vivid leaf green). Full M3 roles below (hand-tuned, WCAG AA contrast on surfaces):

**Light theme**

| Role | Hex | Use |
|---|---|---|
| `primary` | `#177245` | Buttons, active states, progress |
| `onPrimary` | `#FFFFFF` | Text/icons on primary |
| `primaryContainer` | `#A9F0C6` | Hero card, selected chips |
| `onPrimaryContainer` | `#00210F` | Text on primary container |
| `secondary` | `#4E6355` | Secondary buttons, icons |
| `secondaryContainer` | `#D1E8D9` | Tonal chips |
| `tertiary` | `#3A6B4F` | Accent details |
| `error` | `#BA1A1A` | Errors, delete |
| `errorContainer` | `#FFDAD6` | Error card bg |
| `background` | `#F7FBF6` | App background (very light green-white) |
| `surface` | `#F7FBF6` | Cards base |
| `surfaceContainerLow` | `#EFF5EF` | List rows |
| `surfaceContainer` | `#E9EFEA` | Cards, bottom sheet |
| `surfaceContainerHigh` | `#E3EAE4` | Elevated cards |
| `onSurface` | `#191C1A` | Primary text |
| `onSurfaceVariant` | `#404943` | Secondary text |
| `outline` | `#72796F` | Dividers, field borders |
| `outlineVariant` | `#C1C9BF` | Subtle dividers |

**Dark theme**

| Role | Hex | Use |
|---|---|---|
| `primary` | `#7BDAA6` | Buttons, active states |
| `onPrimary` | `#00391F` | Text/icons on primary |
| `primaryContainer` | `#00522F` | Hero card, selected chips |
| `onPrimaryContainer` | `#A9F0C6` | Text on primary container |
| `secondary` | `#B5CCBE` | Secondary |
| `secondaryContainer` | `#33473A` | Tonal chips |
| `tertiary` | `#8FCBA4` | Accent |
| `error` | `#FFB4AB` | Errors |
| `errorContainer` | `#93000A` | Error card bg |
| `background` | `#0E1512` | App background (near-black green) |
| `surface` | `#0E1512` | Cards base |
| `surfaceContainerLow` | `#151D19` | List rows |
| `surfaceContainer` | `#1A221D` | Cards, bottom sheet |
| `surfaceContainerHigh` | `#242E28` | Elevated cards |
| `onSurface` | `#E2E7E3` | Primary text |
| `onSurfaceVariant` | `#BFC9C1` | Secondary text |
| `outline` | `#8A938A` | Dividers |
| `outlineVariant` | `#404943` | Subtle dividers |

Notes:
- Dark background is a green-tinted near-black (`#0E1512`), not pure black — softer, on-brand, OLED-friendly enough; offer a pure-black «AMOLED» option in v2, not v1.
- Dynamic color (Material You, Android 12+): optional toggle in Settings; when ON, the system wallpaper seed overrides this palette. Default OFF so the brand green is the identity.
- Success green = primary itself (no separate success color); warning amber `#B26A00` (light) / `#FFB95E` (dark) for «Wi-Fi only» hints; keep semantic colors to error/warning only.

### 5.2 Typography

- **Font: Vazirmatn** (variable font, weights 100–900, SIL OFL — free to bundle). Persian-first: designed for Persian, excellent on-screen legibility, and it also covers Latin digits/letters cleanly, so one family serves the whole bilingual UI.
- **Bundling:** ship the variable TTF (`Vazirmatn-VariableFont_wght.ttf`) in `res/font/` + a `font-family` XML (`res/font/vazirmatn.xml`); set as the default `fontFamily` in the Compose `Typography` (or `Theme` for Views). Use static weights if variable-font rendering is an issue on old devices: Regular 400, Medium 500, Bold 700. Fallback chain: Vazirmatn → system sans (Roboto/Noto Sans Arabic) so missing glyphs never show tofu.
- **Numbers:** Persian UI uses Persian digits (۱۲۳) in body text via `NumberFormat` with `fa` locale; file sizes and technical values (1080p, MP4, MB/s) stay Latin digits — mixed per M3 guidance and user habit.
- **Scale (Material 3 type scale, Vazirmatn):**

| Role | Size / Weight / Line-height | Use |
|---|---|---|
| Display Small | 36sp / Bold / 44 | Onboarding headlines |
| Headline Medium | 28sp / Bold / 36 | Empty-state headline |
| Headline Small | 24sp / Bold / 32 | Section headers |
| Title Large | 22sp / Medium / 28 | Top app bar (large) |
| Title Medium | 16sp / Medium / 24 | Card titles, dialog titles |
| Title Small | 14sp / Medium / 20 | List titles |
| Body Large | 16sp / Regular / 24 | Main body, URL field |
| Body Medium | 14sp / Regular / 20 | Descriptions, meta |
| Body Small | 12sp / Regular / 16 | Captions, badges |
| Label Large | 14sp / Medium / 20 | Buttons |
| Label Small | 11sp / Medium / 16 | Badges, chips |

- Vazirmatn runs slightly tall — add 2sp extra line-height vs Roboto defaults on body styles and test with long Persian titles (2-line clamp).
- **No ALL-CAPS** anywhere (Persian has no caps; Latin labels use sentence case).

### 5.3 Shape, spacing, elevation

- Shape scale (M3 Expressive): extra-small 4dp (chips), small 8dp (text fields), medium 12dp (cards), large 20dp (hero card, FAB), XL 32dp (dialogs), XXL 48dp top corners (modal bottom sheet), full (buttons, pills).
- Spacing: 8dp grid; screen horizontal padding 16dp; section gaps 16dp; card internal padding 16dp; list row height 72dp (with thumbnail) / 56dp (plain settings row).
- Elevation: use tonal surfaces (surfaceContainer*) instead of shadows wherever possible (M3 guidance); elevated card = level 1 only for the preview card and bottom sheet.
- Motion: M3 Expressive spring (stiffness ~800, damping ~0.8) for sheet + FAB; standard 200–300ms ease for fades; progress bars animate smoothly; shared-element-ish thumbnail scale on card → sheet open (simple scale+fade, not a full transition in v1).

### 5.4 Icons

Material Symbols (rounded, filled when active / outlined when inactive), 24dp, 1.5dp stroke feel. Key icons: `link`, `content_paste`, `download`, `pause`, `close`, `play_arrow`, `share`, `delete`, `more_vert`, `search`, `settings`, `folder`, `music_note`, `image`, `movie`, `check_circle`, `error`, `wifi`, `dark_mode`. No custom icon font in v1.

---

## 6. RTL layout notes (Persian UI)

- `android:supportsRtl="true"` + Compose `LayoutDirection.Rtl` via locale — **never hardcode left/right**; use `start`/`end` everywhere (padding, icons, swipe directions, badges).
- Mirroring: navigation back chevron, progress direction, swipe actions, and the segmented control all flip automatically. **Do not mirror:** media playback icons (play/pause), the download arrow (points down, direction-neutral), platform logos, numbers, URLs, file sizes.
- URLs and file paths are always LTR: wrap in `TextDirection.Ltr` / `unicode-bidi: plaintext` so `https://…` doesn't scramble inside Persian sentences.
- Persian text right-aligned by default; mixed Persian + Latin title lines use `TextAlign.Start` (resolves to right in RTL).
- Bottom nav labels in Persian; badge counts use Persian digits.
- Test checklist: rotate to landscape, font scale 1.3×, and a long Persian title (60+ chars) on every screen.

## 7. Dark mode

- Default: follow system. Settings offers System / Light / Dark.
- All colors come from the token table above — no hardcoded hex in components.
- Thumbnails keep their own colors; scrim under badges is 60% black in both themes.
- Skeleton shimmer: light `#E9EFEA → #F7FBF6`; dark `#242E28 → #1A221D`.
- Pure-black AMOLED mode: v2 option, not v1 (keeps the token table single-source).

## 8. Component inventory (build list)

| Component | M3 component | Where |
|---|---|---|
| Top app bar (large, collapsing) | `LargeTopAppBar` | Home |
| URL field | `OutlinedTextField` + paste/clear trailing icons | Home |
| Filled button (56dp, full) | `Button` | Home, picker footer |
| Outlined button | `OutlinedButton` | Preview card |
| Hero tonal card | `Card` (filled tonal) | Home |
| Platform chips | `AssistChip` / `SuggestionChip` | Home |
| Preview card | `ElevatedCard` | Home |
| Modal bottom sheet | `ModalBottomSheet` | Quality picker |
| Radio rows | `ListItem` + `RadioButton` | Picker |
| Segmented button | `SingleChoiceSegmentedButtonRow` | Downloads |
| Progress | `LinearProgressIndicator` | Downloads, notification |
| Job card | `Card` (filled) | Downloads |
| Swipe actions | `SwipeToDismissBox` | History |
| Snackbar + action | `SnackbarHost` | Undo delete, clipboard hint |
| Dialogs | `AlertDialog` | Delete confirm, theme picker |
| Switch rows | `Switch` in `ListItem` | Settings |
| Empty-state illustration | Custom vector drawable | Home, Downloads |
| Skeleton shimmer | Custom shimmer modifier | Resolving, picker loading |

## 9. Wireframes (text description per screen)

```
HOME (empty)
┌─────────────────────────────┐
│ دانلودر ویدیو        [⚙?]  │  ← large top bar (gear only if needed)
│                             │
│ ┌─────────────────────────┐ │
│ │ لینک را بچسبانید        │ │  ← hero, primaryContainer, 20dp
│ │ از یوتیوب، اینستاگرام…  │ │
│ └─────────────────────────┘ │
│ ┌──────────────────────[📋]│ │  ← URL field, 56dp
│ │ https://…               │ │
│ └─────────────────────────┘ │
│ [      دریافت لینک       ]  │  ← filled button, 56dp
│ پلتفرم‌ها: [YT] [IG] [TT]… │  ← chip row, horizontal scroll
│                             │
│        (↓)                  │
│   هنوز چیزی دانلود نکرده‌اید│
│   لینک را بچسبانید…         │
│   [ چسباندن لینک ]          │
└─────────────────────────────┘

HOME (resolved)
┌─────────────────────────────┐
│ …field + button (collapsed) │
│ ┌─────────────────────────┐ │
│ │ [thumbnail 16:9    ]    │ │
│ │ [▶ 12:34] [YouTube]     │ │
│ │ عنوان ویدیو…            │ │
│ │ کانال • ۱۲:۳۴ • ۴۸ مگ   │ │
│ │ [دانلود] [کیفیت…] [⋮]  │ │
│ └─────────────────────────┘ │
└─────────────────────────────┘

QUALITY SHEET (modal bottom sheet, 48dp top corners)
┌─────────────────────────────┐
│            ———              │  ← drag handle
│ [thumb] عنوان…        [×]   │
│ ─────────────────────────── │
│ ویدیو                       │
│ (•) 1080p Full HD  • ۴۸ مگ [پیشنهادی]
│ ( ) 720p HD        • ۲۵ مگ │
│ ( ) 480p           • ۱۲ مگ │
│ فقط صدا                     │
│ ( ) MP3 320kbps    • ۸ مگ  │
│ ─────────────────────────── │
│ مجموع: ۴۸ مگابایت           │
│ [        دانلود         ]   │
└─────────────────────────────┘

DOWNLOADS — active
┌─────────────────────────────┐
│ دانلودها                    │
│ [ فعال | تکمیل‌شده ]        │  ← segmented
│ ۲ دانلود فعال   [توقف همه]  │
│ ┌─────────────────────────┐ │
│ │[thumb] عنوان…      ۶۸٪   │ │
│ │ ۱۲٫۴ از ۴۸ مگ • ۱۶ ثانیه │ │
│ │ ▓▓▓▓▓▓▓▓░░░░  [⏸] [×]  │ │
│ └─────────────────────────┘ │
└─────────────────────────────┘

DOWNLOADS — history
┌─────────────────────────────┐
│ دانلودها        [🔍]        │
│ [ فعال | تکمیل‌شده ]        │
│ امروز                       │
│ ┌─────────────────────────┐ │
│ │[thumb] عنوان…      [⋮]   │ │  ← swipe → open, swipe ← delete
│ │ یوتیوب • ۴۸ مگ • 1080p   │ │
│ └─────────────────────────┘ │
│ دیروز                       │
│ …                           │
└─────────────────────────────┘

SETTINGS
┌─────────────────────────────┐
│ تنظیمات                     │
│ ظاهر                        │
│ [🌙] تم            سیستم  > │
│ [🎨] رنگ پویا        [✓]   │
│ دانلود                      │
│ [📁] پوشه ذخیره   Downloads>│
│ [★] کیفیت پیش‌فرض  بهترین >│
│ [📶] فقط وای‌فای     [ ]   │
│ درباره                      │
│ نسخه ۱٫۰٫۰                  │
└─────────────────────────────┘
```

## 10. Persian UI strings (full list)

Format: Persian (English). App name: **دانلودر ویدیو** (Video Downloader).

**Navigation**
- خانه (Home) · دانلودها (Downloads) · تنظیمات (Settings)

**Home**
- لینک را بچسبانید (Paste the link)
- از یوتیوب، اینستاگرام، تیک‌تاک، ایکس و … (From YouTube, Instagram, TikTok, X and more)
- لینک ویدیو یا عکس را اینجا بچسبانید (Paste a video or photo link here)
- چسباندن (Paste) · پاک کردن (Clear)
- دریافت لینک (Fetch link) · در حال بررسی… (Checking…)
- پلتفرم‌های پشتیبانی‌شده (Supported platforms)
- لینک یافت شد — چسباندن؟ (Link found — paste?)
- هنوز چیزی دانلود نکرده‌اید (You haven't downloaded anything yet)
- لینک یک ویدیو یا عکس را بچسبانید تا شروع کنیم (Paste a video or photo link to get started)
- چسباندن لینک (Paste link)
- این لینک پشتیبانی نمی‌شود (This link isn't supported)
- لینک معتبر نیست (That doesn't look like a valid link)

**Resolve / errors**
- در حال دریافت اطلاعات… (Getting info…)
- خطا در دریافت لینک (Couldn't fetch the link)
- دوباره تلاش کنید (Try again)
- این محتوا خصوصی یا حذف شده است (This content is private or has been removed)
- اتصال اینترنت را بررسی کنید (Check your internet connection)
- سرور شلوغ است؛ چند لحظه دیگر تلاش کنید (The server is busy — try again in a moment)

**Preview card**
- دانلود (Download) · کیفیت… (Quality…) · دانلود سریع (Quick download)
- کپی لینک (Copy link) · باز کردن در مرورگر (Open in browser)
- عکس (Photo) · ویدیو (Video) · +N مورد دیگر (+N more items)

**Quality picker**
- انتخاب کیفیت (Choose quality)
- ویدیو (Video) · فقط صدا (Audio only) · عکس (Photo)
- پیشنهادی (Recommended) · بهترین (Best)
- بدون صدا (No audio)
- اصلی (Original) · بزرگ (Large) · متوسط (Medium)
- مجموع: … مگابایت (Total: … MB)
- کیفیتی یافت نشد (No qualities found)

**Downloads**
- فعال (Active) · تکمیل‌شده (Completed)
- دانلود فعال (Active downloads) · توقف همه (Pause all) · لغو همه (Cancel all)
- دانلودی در حال انجام نیست (No downloads in progress)
- رفتن به خانه (Go to Home)
- امروز (Today) · دیروز (Yesterday)
- … ثانیه مانده (… seconds left) · … دقیقه مانده (… minutes left)
- متوقف شده (Paused) · در انتظار (Waiting) · ناموفق (Failed)
- دانلود کامل شد (Download complete)
- باز کردن (Open) · اشتراک‌گذاری (Share) · حذف (Delete) · جزئیات (Details)
- حذف شد (Deleted) · بازگشت (Undo)
- آیا مطمئن هستید؟ (Are you sure?) — delete confirm title
- این فایل برای همیشه حذف می‌شود (This file will be permanently deleted)
- لغو (Cancel) · تأیید (Confirm)
- جستجو در دانلودها… (Search downloads…)
- هنوز دانلودی ندارید (You don't have any downloads yet)
- اولین دانلود (First download)
- دانلود دوباره (Download again)

**Notifications**
- در حال دانلود… (Downloading…) · دانلود … کامل شد (Download of … finished)

**Settings**
- ظاهر (Appearance) · تم (Theme) · سیستم (System) · روشن (Light) · تیره (Dark)
- رنگ پویا (Dynamic color) — «رنگ‌ها از تصویر زمینه گرفته می‌شوند» (Colors come from your wallpaper)
- زبان (Language)
- دانلود (Downloads) · پوشه ذخیره (Save folder) · کیفیت پیش‌فرض (Default quality)
- فقط با وای‌فای دانلود کن (Download on Wi-Fi only)
- دانلود سریع بدون انتخاب کیفیت (Quick download without choosing quality)
- درباره (About) · نسخه (Version) · حریم خصوصی (Privacy) · بازخورد (Feedback)
- حریم خصوصی: لینک‌ها فقط برای دانلود استفاده می‌شوند؛ حسابی لازم نیست و چیزی ردیابی نمی‌شود (Privacy: links are only used to download; no account needed, nothing is tracked)

**Onboarding**
- لینک را بچسبانید (Paste the link) — «لینک هر ویدیو یا عکسی را از هر برنامه‌ای به اشتراک بگذارید یا بچسبانید» (Share or paste a link to any video or photo from any app)
- کیفیت را انتخاب کنید (Choose the quality) — «ویدیو، فقط صدا یا عکس — با همان کیفیتی که می‌خواهید» (Video, audio-only or photo — at the quality you want)
- در گالری شما ذخیره می‌شود (Saved to your gallery) — «فایل‌ها مستقیم در پوشه دانلود گوشی ذخیره می‌شوند» (Files go straight to your phone's Downloads folder)
- رد کردن (Skip) · بعدی (Next) · شروع (Start)

**Misc**
- مگابایت (MB) · کیلوبایت (KB) · گیگابایت (GB)
- مگابایت/ثانیه (MB/s)

## 11. Accessibility + small-screen notes

- **Touch targets:** minimum 48×48dp for every interactive element (M3); list rows 56–72dp; bottom-sheet rows 56dp. The primary CTA is 56dp tall and full-width.
- **Contrast:** primary-on-white and on-surface text meet WCAG AA (4.5:1) in both themes — verify with the exact hex above before shipping; `onSurfaceVariant` at 12sp is the floor, never smaller.
- **TalkBack:** every icon button has a `contentDescription` in Persian; progress bars expose `stateDescription` («۶۸ درصد دانلود شده»); the quality sheet announces itself as a dialog; swipe actions have equivalent menu actions (never swipe-only).
- **Font scaling:** layouts must survive 1.3× system font scale — titles clamp to 2 lines with ellipsis, buttons wrap (no fixed heights on text containers), bottom sheet scrolls.
- **Small screens (≤360dp wide, e.g. 5" phones):** horizontal padding drops to 12dp; hero card subline shortens; platform chip row scrolls; preview card meta wraps to 2 lines; segmented button labels shorten to «فعال / کامل‌شده». Test on a 360×640 emulator as the floor.
- **Landscape:** Home becomes two-column (input + hero on one side, preview/history on the other) on width ≥600dp; Downloads list becomes a 2-column grid of cards on tablets.
- **Motion sensitivity:** respect `Reduce motion` — disable spring overshoot and shimmer when the system animator is off; keep state changes instant.
- **One-handed use:** primary actions (fetch, download, pause) sit in the bottom half; bottom nav is thumb-reachable; the quality sheet is bottom-anchored by design.
- **Color independence:** never convey state by color alone — paused shows an icon + text, errors show an icon + text, selected quality shows a radio + «پیشنهادی» chip.
- **Keyboard:** URL field shows the URL keyboard with a «done» action that triggers fetch; focus order follows visual order in RTL.

## 12. What this spec deliberately excludes (v1 scope)

- In-app video player (system viewer in v1), built-in browser, playlist batch-download UI beyond multi-photo posts, accounts/login, ads, AMOLED pure-black theme, download scheduling. These are v2 candidates — adding any of them must not disturb the one-screen core flow above.

## 13. Sources

- Seal / YTDLnis / MediaGrabber / SnapGrab — Material 3 downloader apps, 2025–2026 (open-source, minimal direction)
- SnapTube, VidMate, Videoder, TubeMate — mainstream flow reference (paste → quality → queue); clutter/ads explicitly not copied
- Material 3 Expressive (Google I/O 2025): shape scale (12/20/32/48dp), spring motion, Compose-first guidance
- Vazirmatn (Google Fonts, SIL OFL): variable Persian font, weights 100–900; bundling via `res/font/` + font-family XML
