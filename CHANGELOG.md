# Euthopiar Changelog

All notable releases for **Euthopiar**, an open-source Android app for discovering, organizing, and tracking movies, TV series, and anime.

---

## Euthopiar v1.9.11

A major polish and reliability update across Settings, Profiles, Library, and Cloud Sync.

### What's New
- **Redesigned Settings & Appearance:** Cleaner AMOLED Settings layout with grouped rounded slabs, crisp white icons, faster search, and a new **Ambience source** toggle (pull subtle top-left glow from your profile scene or avatar).
- **Full-Screen Profile Studio & Scenic Banners:** Swipeable **Avatars**, **Scenes**, and **Access** tabs with a locked live preview, grouped **Free / Premium / Premium animated** avatars, a free **Summer Meadow** widescreen banner, and 8 scenic banners unlocked via Euthopiar Store packs and passes.
- **Unified Glass Dialogs & Library Polish:** Consistent blurred spotlight backdrop (`Liquid` and `Frosted` glass modes) across Settings, Home, Library, and Profile dialogs; compact centered **New collection** modal with live title preview and duplicate validation; poster/mosaic delete confirmations; smoother Library sort dropdown.
- **Home, Trailers & Notifications:** Slimmer Home update banner and redesigned Update dialog, crisp Home version pill, trailer preview **Mute / Unmute** toggle, optional notifications for app updates and ticket replies, and in-app ticket Close/Reopen controls.
- **Cloud Sync & Reliability:** Fixed profile/settings overwrite race by tracking per-profile edits and syncing changed setting keys only; improved Catalogs v2 loading reliability and cold-start retry behavior.

---

## Euthopiar v1.9.10

- **Home & Navigation:** Compact top-right catalog filter switcher (defaults to **All**) with logo picker, dedicated catalog rail sub-page, improved section header styles with RTL support, restored ClearLogo artwork on Hero and Details loading screens.
- **Visual Polish & Performance:** Added **Glass performance mode**, **Progressive header blur**, **Display refresh rate** selector, smoother corner geometry, compact long-press quick-action menu (**Save**, **Share**, **Details**), and improved **More Like This** discovery matching.
- **Stability & Sync:** Fixed list key, navigation, and metadata caching crashes; improved Trakt watchlist sync reliability and reduced redundant API calls.

---

## Euthopiar v1.9.9

- **Touch-Freeze Fixes:** Fixed `SeasonSheet` and `ProfileStudioSheet` dismissal paths leaving a scrim overlay active after closing.
- **Favorites Everywhere:** Added a **Favorites** toggle directly inside the **Save / Add to watchlist** sheet across Home and Media Details.
- **Android 15 Updater Hardening:** `AppUpdateManager` now verifies byte completion and package integrity (`com.euthopiar`) before invoking Android's installer.

---

## Euthopiar v1.9.8

- **8 Liquid-Glass App Icons:** Switch launcher icons inside **Settings → Appearance → App icon** (`Obsidian`, `Arctic Slate`, `Midnight Sapphire` free; `Glacier Cyan`, `Emerald Mint`, `Amethyst Glow`, `Imperial Gold`, and `Rose Crimson` via Euthopiar Store).
- **Optical Glass UI & Motion:** Unified dialogs and slide-up sheets with spotlight scrims, IME/inset handling, swipe thresholds, redesigned `EuthopiarSwitch`, `EuthopiarSegmentedControl`, and smoother Ignition launch sequence.
- **Stability & Crash Fixes:** Upgraded DataStore (`1.1.7`) with corruption recovery, fixed Android 10 `NoSuchMethodError`, duplicate list key crashes, numeric preference casts, and toolbar focus guards.
- **Trakt Sync & Support Hub v2:** Hardened Trakt watchlist pagination and token refresh guards; added two-way in-app ticket replies with unread indicators.

---

## Euthopiar v1.9.7

- **Full 8-Language Localization & Arabic RTL:** Localized Home headings, subtitles, section eyebrows, and all 24 regional discovery presets across English, Arabic (RTL), Spanish, French, Hindi, Indonesian, Portuguese (BR), and Turkish.
- **Typography Library & Catalog Rails:** Added built-in font presets and custom `.ttf`/`.otf` import; refined Split Ledger vertical catalog cards with IMDb badge and score.
- **Typo-Tolerant Search & Help Hub:** Fuzzy matching and instant suggestions in Search; added **Settings → Help & Feedback** for bug reports, feature requests, and private tickets.

---

## Euthopiar v1.9.5

- **Multi-Profile Tracking Sync:** Fixed profile isolation across watch history, watchlist, and Continue Tracking sync with Trakt.tv, Simkl, and Google Cloud.
- **Media Details & Episode Guide:** Added 4 selectable Details layouts, hold-to-search back button, cast biography modal, trailers rail, horizontal/vertical episode guide layouts, IMDb ratings, and availability badges.
- **Unified Glass UI & Credits:** Redesigned Gift Box showcase, Final Reel **Euthopiar Credits** view, floating navbar, and continuous superellipse monochrome app icon.

---

## Euthopiar v1.9.2

- **Discovery & Personalization:** Added AI Discover recommender, 8-language RTL localization, 5-step onboarding, editorial Home redesign, persistent metadata caching, and animated pixel avatars.
- **Cloud & Tracker Sync:** Enhanced Trakt/Simkl two-way watchlist and progress sync, TV companion handoff, and Android 13+ shader/Google Sign-In compatibility.

---

## Euthopiar v1.9.0

- **AI Discover Tab:** Curated mood/era/tone discovery powered by your own Google AI Studio API key with seasonal themes.
- **8 Languages + Arabic RTL:** Native in-app localization across English, Hindi, Spanish, Portuguese (BR), Arabic (RTL), French, Indonesian, and Turkish.
- **Editorial Home & 5-Step Onboarding:** Vertical hero slide indicator, centered category wheel, per-tab Hero carousels, and unified `56dp` floating navbar.

---

## Euthopiar v1.8.0 – v1.8.1

- **Liquid Glass Physics:** Directional press/drag spring physics, luminous CTA styling, and subtle ambient glow.
- **Smarter Search & Metadata Caching:** Instant on-device catalog matches, typo tolerance, newer-release ranking, and persistent disk caching for details, logos, ratings, and seasons.

---

## Euthopiar v1.7.0

- **Gift Box & Cosmetics:** Added collectible profile avatars, 9 animated pixel-art scenes, **Euthopiar Credits**, and one-account cosmetic syncing across devices.
- **UI & Startup Polish:** Zero-lag blur dismissal, warm-start flash fix, and 8 redesigned default avatars.

---

## Euthopiar v1.6.0

- **Phone ↔ Android TV Companion v2:** Persistent Wi-Fi pairing with `_euthopiar._tcp.` discovery, QR deep link, circular D-Pad remote, phone keyboard typing, and synced watchlists.
- **Home Anime Tab & Progressive Search:** Dedicated Anime discovery tab and faster progressive catalog search across Movies, Series, and Anime.

---

## Euthopiar v1.4.0

- **Liquid Glass & Frosted Haze Engine:** AGSL optical glass surfaces, 12-pair spring navbar transitions, and RenderNode cycle hardening.

---

## Euthopiar v1.3.0 – v1.3.1

- **Android TV Companion & Cloud Tombstone Sync:** Launched pairing with **Euthopiar TV**, tombstone-based watchlist/history/collection sync, Trakt.tv PKCE OAuth 2.0 hardening, smart cache maintenance, and fast single-flight DoH metadata caching.

---

## Euthopiar v1.2.0

- **Tablet & Landscape Support:** Adaptive window geometry, persistent side navigation rail, and two-column responsive Media Details split view.
- **Sync Efficiency:** Cooldown and content-hash sync policy minimizing redundant cloud requests.
