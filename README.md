# SimpleToob

## Version 0.15.4

I built SimpleToob for people who want to watch YouTube without surrendering the interface to a marketing department. It has native video playback, local subscriptions and playlists, downloads, comments, background audio, optional account integration, and enough customization to keep somebody else's design committee out of your way.

**SimpleToob works well without a Google or YouTube account.** The local lists are there for exactly that reason. Subscriptions, playlists, Saved videos, history, public upload notifications, and supported downloads work without signing in. Your account is an option, not the foundation holding the app together.

I write the application code in Java and keep network requests, parsing, downloads, and database work on background workers. The icon is a deliberately questionable crayon play button. Corporate branding departments can cope.

The official YouTube app is not required, and there is no personal API key or Google developer project to set up. I use public website extraction and optional signed-in website sessions, with the results presented through the app's native interface.

| Requirement | Version |
| --- | --- |
| Minimum Android version | Android 8.0 Oreo, API 26 |
| Current version | 0.15.4 |

SponsorBlock, upload notifications, and account notifications start disabled. Uploading videos is deliberately left out; I built this client for watching and listening.

## Who it is for

SimpleToob is for people who want:

- A useful YouTube client without an account.
- Subscriptions, playlists, Saved videos, and history stored on their own device.
- Screen-off music playback and ordinary media controls.
- Downloads they can pause, resume, and manage.
- Comments, ratings, channel pictures, upload dates, and view counts.
- Optional access to account recommendations, subscriptions, playlists, and account actions.
- Control over themes, colors, darkness, fonts, spacing, buttons, and playback behavior.
- A straightforward video interface that does not funnel everything into a Shorts feed.

## Getting started

1. Install the APK from Releases on Android 8.0 or newer.
2. Search for a video, paste a supported link or video ID, or share a YouTube link to SimpleToob from Android.
3. Use **Save**, **Playlist**, and local subscriptions to build your own library. No account is needed.
4. Use **Listen** on a video or open the **Audio** tab for screen-off playback.
5. Open **Settings** to change appearance, playback, language, imports, or notifications.
6. Sign in through the account icon if you want account features.

## Watching and discovery

Playback uses a native Media3 player. I do not bundle an advertising SDK or hand playback to YouTube's ad-supported embedded player.

The player includes quality selection, playback speed, seeking, captions, fullscreen, resume positions, looping, queue advancement, audio-track selection, and available video chapters. It supports extracted MP4, WebM, and HLS playback, with decoder and format fallback options.

Tap the video to show or hide its controls. Open player options for quality, speed, captions, and retry. The action row scrolls horizontally, so actions such as **Download**, **Playlist**, **Audio track**, and **Chapters** can sit off to the side on a narrow screen.

The link control accepts supported YouTube URLs, video IDs, and embed codes. I extract the video URL from embed markup rather than executing the markup. Supported Shorts and live links can also be opened directly.

Home offers two modes:

- **Popular now:** public regional charts for Music, Gaming, and Trailers. No account required.
- **For you:** recommendations from the selected signed-in YouTube account.

Home remembers its mode and chart selection for each local profile. **Search topic** opens the configurable discovery query. Content language and region can be changed independently in Settings.

Wider screens can use a Home grid. Compact cards use a list, and **Settings > Interface and controls > Home grid on wide screens** controls the grid preference.

## Local subscriptions, playlists, and history

I keep the local library useful on its own. Signing out does not make your saved subscriptions and playlists disappear.

- **Saved:** use **Save** on a video to keep its reference in your library. Saved videos support sorting and queue playback.
- **History:** keeps watched-video references and resume positions. History recording and resume behavior can be changed in Settings.
- **Subscriptions:** open **Subs > Add**, or subscribe from a video. Tap a channel to browse its uploads. Hold a subscription to remove it locally.
- **CSV import:** use **CSV** in Subs and select an extracted Google Takeout `subscriptions.csv` file.
- **Playlists:** create a local playlist from Library or Account, then use a video's **Playlist** action to add it.

Hold a playlist to rename or delete it. Inside a local playlist, hold a video to move it up, move it down, or remove it. **Play queue** starts video playback; **Audio** opens the playlist in the background audio player.

Saved videos and playlists contain video references and metadata. Use **Download** when you want the actual media file stored on your device.

Local subscriptions and YouTube subscriptions are separate choices. Removing a local entry does not unsubscribe on YouTube, and an account import can restore a channel you still follow there.

## Subscription notifications and sorting

Open **Settings > Profiles and library > Subscription notifications** for upload alerts, account alerts, sorting, and check intervals.

In 0.10.1, I replaced the XML-feed checker with background reads of the channels' public Videos pages. The app extracts their upload data, stores it locally, and works through the complete subscription list. It uses up to two channel workers, reduced to one during video or audio playback.

The default interval is **every six hours**. Available choices are 15 minutes, 30 minutes, one hour, two hours, six hours, twelve hours, and 24 hours. Previously saved interval selections are retained. **Check now** checks the full list immediately.

Enable **New upload notifications** and allow Android notifications when prompted. The first successful check establishes a quiet baseline, including for channels with no videos yet. Later checks compare video IDs against that local history and notify about new uploads.

Enable **Sort subscriptions by latest upload** to put channels with the newest known upload first. I cache publication information and refresh it during checks. Channels without a known date appear at the bottom, with alphabetical ordering for ties. Sorting can update without enabling upload alerts.

The settings page shows check progress, the last attempt, and useful failure messages. Successful results are kept if a check is interrupted. Subscription checks work without signing in, and account-notification errors are reported separately.

## Comments, ratings, and account notifications

Public comments load independently of playback and sign-in. Tap the Comments preview beneath a video to open the native panel, then read replies, refresh, or load more pages. Automatic loading and the maximum number of loaded comments are configurable.

Comment composition includes local draft storage. Posting requires a signed-in session, and a draft is retained until submission is confirmed.

Likes use available YouTube metadata. Dislikes can come from Return YouTube Dislike, with an optional additional Invidious source. Dislike figures are labeled as estimates, and I do not add overlapping estimates together.

Video cards, watch pages, playlists, and account video lists can show view counts and upload dates. Their visibility is configurable.

Enable **Comment and account notifications** on the notifications settings page to check the selected account's YouTube inbox. The toolbar bell and **Account > Notifications** open the native inbox, which includes comments, replies, and other notices YouTube provides.

The first account check establishes a quiet baseline. Later new unread notices can trigger Android alerts. Open a supported notice to view its video and comments or its channel inside SimpleToob. Opening it locally does not mark it read on YouTube.

## My channel

Open **Account > My channel** to browse your own public uploads and play them through the regular video or Audio player. I look for the selected account's channel link when signed in.

You can also save a public channel URL or handle under **Settings > Content and account behavior > My channel link**. That works without an account and takes priority over automatic discovery. Links are kept separately for local profiles and accounts, so changing a bookmark does not switch your Google account.

## Screen-off audio and music

The **Audio** tab plays Saved videos and local or imported playlists using public audio-only streams. Use **Listen** on a watch page for a single video, or **Audio** inside a playlist for its queue.

Audio includes screen-off playback, media notification and lock-screen controls, previous and next track, seeking, shuffle, repeat, retry, and a sleep timer. Audio options also contain track selection, chapters, and **Undo sponsor skip**.

Regular video playback pauses when you leave the player or lock the phone. Use Audio when you want the music to keep playing.

I prefer tracks marked as original before comparing bitrate. If original-role metadata is absent, unlabelled tracks take priority over explicitly dubbed tracks. Interface language does not force the soundtrack into that language.

Use **Audio track** on the watch page or in Audio options to choose an available original, dubbed, descriptive, or alternate track. Switching tracks preserves playback position and playing/paused state where the source supports it.

## SponsorBlock and chapters

SponsorBlock starts disabled. Enable it under **Settings > Playback > SponsorBlock** to skip available segments in the sponsor category during video and audio playback.

After a skip, **Undo sponsor skip** in the watch action row or Audio options returns to that interval. SponsorBlock changes playback position; downloaded files retain their original content.

I use hash-prefix lookups for SponsorBlock and keep saved YouTube account cookies out of those requests.

When chapter information is available, choose **Chapters** from the watch action row or Audio options. Selecting a chapter seeks to its timestamp.

## Downloads

Choose an available MP4 quality on the watch page, select **Download**, and choose a destination through Android's file picker. Open **Settings > Profiles and library > Downloads** to manage the queue.

Downloads keep progress and resumable state locally, refresh stream links when needed, and support separate audio/video tracks joined into an MP4. They can continue after leaving the player. Network restrictions and the download connection count are configurable.

| Action | What it does |
| --- | --- |
| **Pause** | Keeps partial files and pauses the job. |
| **Resume** | Retries the job and reuses matching completed chunks. |
| **Retry** | Tries a failed entry again. |
| **Cancel download** | Removes partial files and attempts to remove the incomplete destination. |
| **Remove from list** | Removes the queue entry while keeping a completed download. |
| **Open file** | Opens the completed file through an available Android app. |

To download a playlist, open a local, imported, or supported remote playlist and choose **Download playlist**. Select a folder once; each video becomes its own MP4 job. An individual failure does not stop the remaining queued videos.

Public playlists and public media do not require an account. Imported playlists remain available locally after signing out.

## Optional account integration

Signing in adds account features to the same app and local library:

- Account verification and profile pictures.
- Native Home recommendations.
- Account subscription, history, and liked-video feeds.
- Likes, dislikes, and clearing a reaction.
- Comment submission and subscription actions.
- Playlist creation and adding videos to YouTube playlists.
- Subscription and playlist imports into the regular local collections.

Open the account icon and choose sign-in. Complete account selection inside the in-app window, use **Finish sign-in** if needed, then confirm the displayed identity with **Use this account**. I check the candidate session before replacing the saved account; a failed candidate leaves the previous saved session in place.

Use **Choose another account** or **Choose a YouTube channel** to change the selected account or channel. The account-window menu also includes **Restart account window** and **Clear sign-in web data**. These recovery actions leave local subscriptions, playlists, Saved videos, and history intact.

SimpleToob keeps its own session. Being signed into Android does not automatically sign the app in. Account features use website-session requests rather than requiring you to register a Google OAuth client or obtain a personal YouTube Data API key.

## Subscription and playlist imports

Open **Import & schedule** from Subs, Playlists, or Account, or use **Settings > Profiles and library > Account imports**.

Subscriptions and playlists have independent manual, launch-time, and automatic interval controls. Import intervals include presets and custom values from 15 minutes to seven days. Scheduled and launch-time importing start disabled. **Refresh imports after account switching** starts enabled and requests a refresh after selecting a different account or channel.

Imports copy account collections into the same local lists used elsewhere in the app. Automatic imports run while signed in and pause while signed out. Changing the account or local profile stops work associated with the previous session.

| Import mode | Behavior |
| --- | --- |
| **Merge** | Keeps collections that disappear from later account results. |
| **Mirror** | Removes missing previously imported collections for that account, while protecting local-only items and locally edited playlists. |

Unedited imported playlists refresh from YouTube. Locally edited copies are protected until you choose **Allow refresh from YouTube**.

While signed in, collection views normally show local items and the selected account's imports. **Show all account imports** restores the combined view. Signing out keeps saved imports available locally and stops synchronization. Local edits are not automatically uploaded.

## Appearance, language, and behavior

I made the interface configurable because your phone should not need a product manager's permission to use a different shade of gray.

| Settings category | Controls |
| --- | --- |
| **Appearance** | System, light, and dark themes; dark-background brightness including black; warm, cool, and neutral gray tones; preset or custom RGB accents; launcher icons; interface language. |
| **Interface and controls** | Square or rounded buttons, corner radius, fonts, text size, spacing, compact cards, visible card details, and Home grids. |
| **Playback** | Preferred quality and speed, autoplay, queue advancement, resume positions, looping, seeking, captions, screen-awake behavior, and SponsorBlock. |
| **Playback engine** | Rendering surface, codec preferences, decoder and format fallback, buffer budgets, progressive CDN chunking, and download connections. |
| **Profiles and library** | Local profiles, collections, imports, Downloads, subscription sorting, and notifications. |
| **Comments and ratings** | Automatic comment loading, comment limits, rating providers, and dislike estimates. |
| **Content and account behavior** | My channel link, content language and region, filtering, and subscription-action preferences. |

Launcher choices include the crayon icon, blue crayon, and monochrome. The interface adjusts to the current window size, including rotation, folding, split-screen, and keyboard changes.

I include English, Simplified Chinese, Hindi, Spanish, Arabic, French, and Bengali. The first launch selects a supported language from the device preferences, with English as the fallback. Change it under **Settings > Appearance > Interface language**, or choose **Use device language**. Arabic includes right-to-left layout support.

Translations are bundled with the app. Interface language, content language, region, captions, and audio-track selection are separate settings. Video titles, channel names, playlist names, and comments retain their supplied language.

## Local data and privacy

Subscriptions, playlists, Saved videos, history, and download queues stay in app-private storage, separated by local profile. Completed downloads go to the destination you choose. Clearing Android app data or uninstalling removes the app-private collections and saved sessions.

I encrypt saved native YouTube sessions with Android Keystore. The in-app account window also keeps cookies and page storage for sign-in. Removing the app session leaves local collections available.

I have not added an analytics SDK, and I do not upload the local watch-history database to train account recommendations. Requests go to YouTube, image hosts, and the optional providers needed for the features you enable.

## Screenshots

### Flat

<p align="center">
  <img src="screenshots/flat/1.png" width="32%" />
  <img src="screenshots/flat/2.png" width="32%" />
  <img src="screenshots/flat/3.png" width="32%" />
</p>
<p align="center">
  <img src="screenshots/flat/5.png" width="32%" />
  <img src="screenshots/flat/4.png" width="32%" />
  <img src="screenshots/flat/6.png" width="32%" />
</p>

### Skeuomorphic

<p align="center">
  <img src="screenshots/skeumorphic/1.png" width="32%" />
  <img src="screenshots/skeumorphic/2.png" width="32%" />
  <img src="screenshots/skeumorphic/3.png" width="32%" />
</p>
<p align="center">
  <img src="screenshots/skeumorphic/4.png" width="32%" />
  <img src="screenshots/skeumorphic/5.png" width="32%" />
  <img src="screenshots/skeumorphic/6.png" width="32%" />
</p>

## Complete changelog

I keep the release history below. The feature descriptions above describe the current version.

<details>
<summary>Full release history</summary>

## 0.15.4 - Fix missing Play All button from playlists

- Added Play All button to playlists

## 0.15.3 - Fix Home grid crashes in touch mode

- fixed the Home crash that requested video -1 from a loaded list. The grid was using an inherited scroll-restoration method that leaves its selected position invalid in touch mode.
- switched restoration to GridView's own selection path and apply the saved pixel offset after a valid row has been laid out.
- clamp restored video positions and discard outdated restoration callbacks when a newer position is requested.
- automatically retry normal cards once after updating from the recovery build, while retaining its saved diagnostic report. Later failures can still use the basic-list fallback.

## 0.15.2 - Video grid recovery and saved diagnostics

- added a basic single-column fallback when video cards fail during binding, measurement, layout, drawing, or resizing. The fallback keeps video playback and the three-dot actions available.
- remember the fallback after restarting the app so a failed grid does not repeatedly block Home.
- retain the grid exception type, code location, and rendering stage in the in-app diagnostics. Exception messages, page data, cookies, and passwords are excluded from the saved grid trace.
- added Copy report and Retry normal video layout to Playback diagnostics. Choosing a video layout also retries the normal renderer.
- guarded recycled-card tags before reusing them and translated the new controls into all seven interface languages.

## 0.15.1 - Afterburner background and bundled notices

- removed the blue flame drawing from the Afterburner background, including its path and exhaust shader.
- aligned the carbon-fiber weave horizontally and vertically instead of rotating it diagonally.
- changed the background to a vertical gradient from dark at the bottom to medium gray at the top, with lighting that remains visible over the carbon texture.
- consolidated bundled notices, full license text, and informational dependency descriptors into one `NOTICES.txt` asset. I retained the text and removed the separate duplicate resource entries.
- made Open-source notices display that single bundled file inside the app. Runtime data, registrations, and version metadata remain available to the libraries.
- removed the obsolete separate license blurb and updated the theme description in all seven interface languages.

## 0.15.0 - Adaptive video layouts and woven carbon

- redrew the carbon-fiber texture with diagonal twill hatching, alternating over-and-under bundles, and fine individual strands. The texture still uses a small cached tile.
- removed the flame from the Afterburner icon artwork and launcher icon, keeping the jet/play design and blue accent details.
- replaced the Home-only grid with one responsive video-card layout across Home, search, channels, Saved, history, playlists, and the watch queue.
- calculate columns from the list’s measured width and update them when a foldable opens or closes, the device rotates, or the window is resized. Reflow uses the loaded rows without requesting another feed page.
- added Automatic, Single column, and Compact rows modes; separate phone and large-screen column settings; preferred visible rows; automatic minimum card width; card spacing; and video title lines.
- keep text readable when density settings are too tight. Thumbnails crop rather than stretch, and columns reduce when a window is too narrow.
- retain loaded browse and playlist pages, continuation state, and scroll position across configuration changes. The watch queue also restores its position.
- added a quick layout choice to browse menus and replaced the older Home grid and compact-card switches with the shared layout controls. Existing saved choices carry forward.
- translated the new layout controls into all seven interface languages.

## 0.14.0 - Afterburner Tribute

- added Afterburner Tribute as a third theme pack, inspired by A.C.R. Development’s CM9/CM10 Afterburner theme and aircraft instrument panels.
- drew carbon-fiber gradient surfaces with red and orange illuminated edges, blue exhaust-flame details, and original aviation/HUD icons.
- themed the search bar, tab headers, navigation, video and subscription cards, audio controls, settings, dialogs, progress bars, switches, selection controls, and unread dots.
- added separate Glow strength and Carbon fiber strength controls, including zero-effect settings. The pack supports light and dark modes, custom icon colors, and the existing square/rounded button setting.
- save the Afterburner accent separately so selecting or customizing it preserves the other packs’ accent. Its icon pack can also be used independently.
- added a matching optional launcher icon with an aircraft/play silhouette and blue exhaust.
- kept the effects static, reused small carbon textures, and cached vector paths.
- translated the new appearance controls into all seven interface languages.

## 0.13.4 - YouTube link handling

- registered YouTube website domains with Android App Links so they appear in supported-link settings. Normal web links, typed links, and native YouTube schemes retain separate matching rules.
- added a native Open YouTube links settings screen with Android’s current per-domain status, a direct setup button, and automatic status refresh after returning from system settings.
- handle shared styled text, HTML links, and links supplied through Android ClipData, including Discord-style share links.
- added bounded handling for YouTube attribution and redirect links, plus formatted links copied from messages. Video timestamps, playlists, and channel destinations are preserved.
- documented Android’s one-time supported-link approval and the handoff needed when another app keeps links in its own browser.
- translated the new link controls into all seven interface languages.

## 0.13.3 - Finish sign-in correction

- fixed account selection during a first sign-in requiring an already-saved login. Pending browser sessions now use the same candidate-session scope for both loading the picker and checking the chosen account.
- enabled Use this account when the picker contains one account. The explicit button tap verifies and saves that displayed account; multiple-account selection still asks for a choice and confirmation.
- disable the footer while a check is running and restore its action after a failed attempt. Expired account lists reload before another confirmation attempt.
- include early channel-selection scope failures in the diagnostic stage instead of recording only a generic verification failure.
- retain profile and session-revision checks, so switching profiles, signing out, or replacing the account invalidates old callbacks.

## 0.13.2 - Account-list compatibility and fallback

- added a bounded desktop WEB fallback when the mobile account-list response contains no usable channels. The selected Google account, YouTube channel, and visitor metadata stay intact.
- read desktop client metadata through a private cookie copy. This does not navigate the visible sign-in page or replace its session.
- added confirmation through the current-account menu when a full channel list is unavailable. I require a recognized current-account header and a channel link or handle before offering that fallback identity.
- fixed account sections being mistaken for separate Google accounts. Channels grouped under separate headings retain the selected account unless the response explicitly supplies another account index.
- read account indices supplied by section headers and recognize bare account rows inside account sections.
- use the same account-list compatibility path when verifying saved sessions, preserving import ownership and account identity checks.
- added response-shape flags and row counts to diagnostics without names, email addresses, identifiers, cookies, or page content.
- keep disabled channels and ambiguous or mismatched identities from becoming a confirmed account through fallback handling.

## 0.13.1 - Preserve the signed-in page during account handoff

- use the request context already loaded by the sign-in page, including its account, channel, browser identity, and mobile or desktop client headers. The handoff no longer discards that selection and blindly fetches another home-page context.
- keep the sign-in browser visible and running until the account list is ready. Finishing and saving still require explicit taps.
- use the confirmed account-list response when selecting the currently active channel, without another home-page fetch that could change the selected context.
- allow longer, bounded read-only sign-in redirect chains for regional Google cookie bridges. Requests retain normal cookie-origin rules, and account writes are never automatically replayed.
- retain cookies missing from a provider's detailed session export using an origin-scoped fallback, while preserving known cookie attributes.
- distinguish page metadata, session capture, account-list loading, channel selection, verification, and saving in the diagnostic report. Failures include fixed reason codes and HTTP status without exposing credentials or page content.
- ignore duplicate completion callbacks after an account check has ended and distinguish a new channel-selection attempt from the initial Finish sign-in action.

## 0.13.0 - Native account and channel switching

- replaced YouTube's cramped web channel picker with a native account switcher, including account names, pictures, and the currently selected account.
- added separately saved sessions for multiple Google accounts and YouTube channels. Returning to a saved account restores its own session and imported collections.
- removed automatic sign-in finishing. The sign-in page stays open until Finish sign-in is tapped, followed by an explicit channel choice and Use this account confirmation.
- follow YouTube's own supplied channel-selection link when available and verify the resulting identity before saving it. Failed, cancelled, or stale switches keep the previous account active.
- migrate an existing saved login into the new account list without requiring a fresh sign-in.
- added Add Google account, Choose a YouTube channel, and Use without an account. Removing one saved account leaves other sessions and local collections intact.
- refresh account-specific feeds and apply the existing import-after-switch setting when the selected account changes.
- removed the old desktop-picker layout injection and automatic web-picker routing, and translated the new native controls into all seven interface languages.
- kept the Java browser/session backend, background request workers, and the working Google sign-in redirect handling.

## 0.12.3 - Fix blocked Google sign-in redirects (build 32)

- removed hostname filtering from the interactive HTTPS sign-in browser. It no longer cancels Google's GDS recovery/profile prompts, regional redirects, CAPTCHA resources, or organization-managed SSO pages because a hostname is missing from a list.
- separated browser navigation from the existing cookie-storage scope. Native YouTube account requests keep their current transport and cookie rules.
- removed the unused handoff state machine and the unused software-rendering compatibility overload. The Java browser, session engine, background workers, account confirmation, and in-app diagnostics remain in place.

## 0.12.3 - Browser cancellation diagnostics (build 31)

- added Sign-in diagnostics to the account window menu, with a Copy report button.
- record the Java browser's navigation decisions, explicit loading cancellations, popup limits, window changes, renderer exits, and account handoff stages in a bounded report.
- exclude passwords, cookie values, page contents, headers, and URL paths or parameters from the report.

## 0.12.3 - Sign-in completion handoff (build 30)

- made Finish sign-in check the current browser session even when Google's page remains open after the password step. YouTube still verifies the account before I offer to save it.
- handle the original sign-in window closing instead of leaving its inactive view on screen. The app checks the transferred session and offers Retry if no usable session arrived.
- keep a background helper window closing from cancelling verification on the foreground page.
- preserve the pending browser profile across activity recreation after its window closes.

## 0.12.3 - Browser layer and sign-in identity (build 29)

- moved browser windows, history, page loading, popups, and lifecycle handling into a reusable Java browser tab underneath the account interface.
- restored the installed engine's default identity for interactive sign-in. Native YouTube WEB requests keep their separate request context.
- enabled normal browser-created helper windows, kept automatic blank helpers behind the active form, and bounded the number of windows.
- start a fresh pending login instead of restoring a rejection page created with the earlier desktop identity. Existing verified sessions are retained.
- stop an expired sign-in candidate from falling back to a different saved account's cookie store.
- included the Gradle configuration alongside the app source so the browser dependency is part of the project.

## 0.12.3 - Browser and session engine rebuild (build 28)

- replaced the hidden sign-in page and native password-form adapter with a full-size interactive browser window. Google handles its own forms and security checks directly.
- added a Java session engine shared by the sign-in browser and account request workers. Response cookies now rotate in that session instead of being discarded.
- separated pending sign-ins from the saved account. Closing or failing a sign-in keeps the working account and local collections.
- gave each account session its own browser profile where the installed browser runtime supports profiles, with a scoped cookie-store fallback for older runtimes.
- moved public extraction and account requests onto the same bounded Java HTTP transport. Account writes are never automatically replayed after a redirect.
- removed the sign-in form polling and synthetic password submission. Browser navigation and page state stay in place when switching away and returning.
- kept the displayed version at 0.12.3 and increased the internal update number.

## 0.12.5 - Stop sign-in warnings from trapping the login page

- removed modal warnings from automatic account-page navigation and load errors, so repeated requests cannot keep covering the form or stealing focus.
- allowed Google’s published regional account domains and normal cookie sign-in pages inside the account window, while keeping native account requests restricted as before.
- stopped blank browser-helper URLs and app redirects pointing at the current page from restarting the login document.
- restricted redirect-counter resets to actual touch or keyboard input. Page navigation flags can no longer reset the counter.
- added deduplicated sign-in diagnostics containing only destination schemes and hostnames, with no paths, query strings, account details or session values.

## 0.12.4 - Keep sign-in profile selection open

- stopped automatic session detection from hiding the sign-in page before an account or channel has been chosen. Account checking now begins with Finish sign-in.
- kept YouTube app-opening redirects inside the account window so they cannot close it and jump to Home.
- changed saved browser sessions to open the channel chooser instead of going straight to the previously selected account.
- canceled stale checks when the page changes or receives input, and expanded recognition of mobile account and channel selection pages.

## 0.12.3 - final touches
  
- Patched the likely video-to-Audio crash path and preserved playback position.
- Added YouTube link handling for videos, Shorts, playlists and channels.
- Fixed avatar clipping. Square/rounded now follows the button shape setting in both themes.

## 0.12.2 - Classic Gloss completion

- Completed Classic Gloss styling for Home controls, including Popular now, For you, Music, Gaming, and Trailers.
- Centered the empty search hint horizontally and vertically, with balanced controls on either side.
- Added raised surfaces to video cards and subscription rows.
- Fixed thumbnail loading covering the themed background. Frames and glass reflections now remain above loaded images.
- Extended artwork framing to channel pictures, account pictures, audio artwork, and watch-queue thumbnails.
- Added glossy music transport buttons with matching play/pause glyphs.
- Added styled active states for shuffle and repeat.
- Added glossy tab headers and embossed titles.
- Themed Sign in / switch account, Verify saved session, and Remove saved session.
- Fixed Classic Gloss outlined buttons losing their gradients and bevels.
- Adjusted borders and bevels to scale with display density.
- Preserved content padding inside framed rows.
- Added matching Gaming and Trailers icons.

## 0.12.1 - Audio integration and interface fixes

- Moved Audio into the main tab interface with the shared navigation bar.
- Removed the duplicate Audio player shortcut from Settings.
- Connected Audio to normal Back navigation and tab-state restoration.
- Preserved the displayed audio queue while its media controller reconnects after app switching.
- Reworked app-resume handling to address disappearing interface sections.
- Changed Subscriptions, Saved, and History to refresh their data in place while preserving the current list position.
- Preserved settings scroll position after toggles, option changes, theme changes, and interface recreation.
- Preserved scroll position in notification and import settings.
- Changed notification-check progress to update without rebuilding the entire settings page.
- Cleared stale search focus and dismissed the keyboard when changing tabs.
- Removed background dimming from option dialogs.
- Corrected the flat button-appearance and corner-radius icons.

## 0.12.0 - Temporary watch queue and channel playback

- Added a dedicated, memory-only watch queue that clears when the app closes.
- Kept watch queues separate for each local profile.
- Added **Add to queue** to video menus throughout browsing, Saved, History, and playlists.
- Added an **Add to queue** action beneath the video player.
- Added watch-queue access from the main toolbar, video player, and Library.
- Added queue playback, reordering, individual removal, and clearing.
- Added thumbnails, numbered entries, channel names, and a current-video indicator to the queue.
- Connected the video player's previous/next controls to the current watch queue.
- Added automatic watch-queue advancement, enabled by default, with its own Playback setting.
- Added channel **Play all**, which queues up to 50 public videos in channel order and starts playback.
- Preserved unrelated queued videos when adding a channel batch and avoided duplicate entries.
- Kept channel collection on background workers, fetching listing metadata without extracting streams for every queued video.
- Added three-dot menus to playlist video rows.
- Added custom queue and add-to-queue icons.
- Fixed Text icon-color mode to consistently use the theme's text color.
- Added translations for the new queue controls and messages across all seven interface languages.

## 0.11.0 - Theme packs, custom icons, and subscription dots

### Appearance

- Introduced **Flat minimal** and **Classic gloss** theme packs.
- Added separate icon styles for both packs.
- Added independent theme-pack and icon-pack selection.
- Added **Follow theme**, **Outlined**, and **Filled** button styles.
- Added Pack colors, Accent, Text, and Custom icon-color modes.
- Added custom hexadecimal icon colors and adjustable gloss strength.
- Integrated the packs with the existing light/dark mode, dark-gray brightness, tone, accent, font, radius, and square-button settings.
- Added custom styling for shared buttons, switches, sliders, dialogs, selectors, toolbars, and player actions.
- Added Flat minimal and Classic gloss launcher-icon choices alongside the existing launcher icons.
- Replaced generic notification icons with custom upload, account, download, and music icons.
- Added custom media-notification transport icons.
- Added scalable, cached vector drawing for application icons.
- Made appearance changes refresh previously opened screens when returning to them.

### Subscription dots

- Added unread dots beside subscribed channels whose latest known upload has not been played.
- Tracked viewed state locally without requiring an account.
- Cleared the corresponding dot when video or audio playback starts.
- Used existing watch history to recognize previously played uploads.
- Kept viewed markers working when ordinary watch-history recording is disabled.
- Kept viewed state separate for each local profile.
- Added long-press actions to open the latest upload and mark it viewed or unviewed.
- Added **Mark all latest uploads viewed**.
- Added a toggle for subscription unread dots.
- Connected dot updates to scheduled subscription checks independently of Android notification permission.
- Added translations for theme controls and viewed-state actions across all seven interface languages.

## 0.10.1 - Website-based subscription checking

- I replaced the failing XML-feed checker with background requests to public YouTube channel Videos pages.
- Removed the previous 64-channel cutoff and 90-second scan budget so checks work through the complete subscription list.
- Used two channel-checking workers, reduced to one during video or audio playback.
- Changed the default checking interval to **six hours**, while preserving previously saved interval selections.
- Expanded interval choices to 15 minutes, 30 minutes, one hour, two hours, six hours, twelve hours, and 24 hours.
- Changed **Check now** to check the complete list immediately, bypassing the normal interval and recent-failure cooldown.
- Added live progress updates during subscription checks.
- Separated channel-check failures from account-notification failures.
- Added clearer messages for connection failures, timeouts, unavailable channels, request limiting, verification pages, and unsupported layouts.
- Added a cooldown for failed automatic checks, with immediate retries available manually.
- Added support for newer channel-card layouts, abbreviated upload ages, and ISO publication dates.
- Added publication-date extraction from the newest video's watch-page metadata when available.
- Cached known publication dates for unchanged latest uploads.
- Changed new-upload detection to compare video IDs against locally stored history, preventing changing relative ages from making old videos appear new.
- Preserved quiet first-check baselines, including channels that initially have no uploads.
- Filtered advertisements, identifiable upcoming premieres, and live/upcoming badges from upload checks.
- Checked that returned pages identify the expected channel and selected Videos tab.
- Added compressed requests, timeouts, cancellation handling, response-size controls, and restricted redirects.
- Preserved completed channel results when a background check is interrupted.
- Allowed latest-upload sorting to refresh without enabling upload notifications.
- Connected the sorting toggle directly to update scheduling.
- Updated notification explanations and error messages across all seven interface languages.
- Consolidated internal helper files for easier source uploads through GitHub's web uploader.
- Standardized source downloads to contain only `app/src/main`.

### 0.10.0 - notifications, version reporting, and subscription sorting

- Added separate opt-in controls for subscription upload notifications and signed-in account notifications.
- Added a native notification inbox, accessible from the toolbar bell and Account page.
- Added support for comment, reply, and other notices supplied by the selected account's YouTube notification inbox.
- Added manual inbox refresh, saved recent notifications, and unread indicators.
- Added native notification actions that open supported videos, comments panels, or channels inside SimpleToob.
- Added Android notification permission handling, notification-channel status messages, and a shortcut to Android's notification settings.
- Added configurable background checking, manual checks, check status, and last-attempt information.
- Added **Sort subscriptions by latest upload**, using cached publication dates. Channels without known dates appear last; equal dates use alphabetical ordering.
- Added local upload snapshots and notification history to prevent repeated alerts. First successful checks establish a silent baseline.
- Preserved existing cached information when checks fail.
- Added separate background workers for update checking and retained serialized database access.
- Allowed subscription checks during playback.
- Initially introduced XML-feed checking with a 64-channel limit and rotating batches. I replaced that implementation in 0.10.1 after it failed in practice.
- Fixed the outdated About-page version.
- Changed About and Diagnostics to read the installed package's actual version.
- Removed hardcoded release numbers from translated About labels.

### 0.9.0 - Creature Comforts

Added:

- Optional SponsorBlock sponsor skipping in video and audio playback.
- Undo sponsor skip in the watch action row and Audio options.
- Hash-prefix SponsorBlock lookups without saved account cookies, votes, submissions, or viewed-segment reports.
- Persistent per-profile MP4 download queues.
- Pause, explicit resume, retry, cancellation, removal, and opening completed files.
- Verified partial-file retention and atomic chunk checkpoints.
- Fresh extraction of expiring media links on later attempts.
- Media-version, size, and format checks before reusing partial data.
- Safe track restart when a matching representation cannot be established.
- Optional public subscription notifications without an account.
- Silent initial notification baselines, bounded rotating checks, and duplicate suppression.
- Native video/audio chapter selection.
- Local, imported, and supported remote playlist download snapshots.
- A folder picker for playlist downloads.
- A 500-entry queue limit per profile and a bounded remote-page read.
- Independent failure handling for individual playlist videos.
- Updated the interface text in all seven languages.

Changed and strengthened:

- Tracked Activity-owned work and cancelled it on destruction.
- Removed pending result callbacks and pruned finished tasks.
- Closed replaced or canceled SponsorBlock requests and rejected stale results.
- Serialized download commands and service-instance handoff.
- Kept queued jobs from starting ahead of pending pause/cancel controls.
- Retained interrupted jobs as paused work.
- Stopped further previous-profile transfers after a profile change.
- Released sockets, streams, workers, wake locks, database helpers, extractors, and muxers.
- Shared one bounded sample buffer between muxed tracks.
- Kept download-job metadata free of expiring stream URLs.
- Kept the Java application, native interface, optional sign-in, Android 8.0 support, and existing signing identity.

### 0.8.1 - Account-switch/import fixes and video details

Fixed and changed:

- Stopped the YouTube website at a signed-in landing and handed off to native Account ready / Use this account controls.
- Kept candidate selection in memory until verification.
- Enforced a redirect-chain limit alongside the fast-loop timer.
- Prevented inherited gesture flags from resetting redirect budgets; actual user interaction and explicit retries can reset them.
- Verified candidate sessions before replacing the saved account.
- Committed encrypted cookies, selected account/channel, and verified identity together with profile/revision checks.
- Rejected mismatched explicit page/account contexts and comparable selected-channel tokens.
- Avoided assuming account zero when selection metadata is absent.
- Used selected-account authenticated browse requests for initial and continuation subscription/playlist pages.
- Refused signed-out or unrecognized collection responses without treating them as empty remote collections.
- Scoped signed-in collection views and playlist choosers to local items plus the selected account's imports.
- Preserved stored collections and the signed-out combined view.
- Refreshed subscription results as soon as their transaction commits, independently of slower playlist imports.
- Showed import progress on Subs.
- Rebound playlist views to the current local profile after a profile change.
- Preserved Home recommendations, original-audio selection, background Audio, local collections, and the existing signing identity.

Added:

- Added Choose another account on the native handoff.
- Added Choose a YouTube channel in account-window options.
- Added Show all account imports.
- Added Refresh imports after account switching, enabled by default.
- View counts and upload dates on cards, watch pages, playlists, and account video lists.
- Independent view-count and upload-date display toggles.
- Backward-compatible metadata fields.
- Reuse of extracted numbers, exact dates, and supplied website text without per-card fetches or invented timestamps.
- Added translated interface and error messages across all seven languages.

### 0.8.0 - Recommendations and regional Home charts

Added:

- Popular now and For you inside the existing Home screen.
- Regional Music, Gaming, and Trailers charts.
- Native selected-account Home recommendations.
- Server-order card parsing, pagination, refresh, and empty/retry states.
- Sign-in and Browse Popular now choices when For you is selected while signed out.
- Per-profile Home mode and chart preferences.
- Home grids at wider window sizes, with a grid toggle and compact-list behavior.
- In-memory retention of loaded Home pages and scroll position across Activity recreation.
- Added translated Home controls and messages across all seven languages.

Fixed and changed:

- Replaced the "new videos" search masquerading as Popular with actual category charts.
- Retained the discovery query as an explicit Search topic action.
- Routed Account → Your home feed into the shared Home screen.
- Preserved mixed classic/modern card order and supplied metadata.
- Excluded ad/Shorts wrappers and unrelated continuation markers.
- Honored blocked-channel and short-video filters.
- Added a dedicated bounded recommendation-read pool.
- Cached public chart first pages for five minutes and account first pages for two minutes.
- Kept private feed snapshots and cursors in memory, bounded and scoped to the current account/profile/settings.
- Cleared private feed state after account changes or sign-out.
- Rejected late results and expired or repeated cursors.
- Refused to label a signed-out response as personal recommendations.
- Used consistent selected-account/delegation context for initial and continuation requests.
- Kept local watch history local.

### 0.7.0 - Interface languages and original audio

Added:

- English, Simplified Chinese, Hindi, Spanish, Arabic, French, and Bengali interface resources.
- First-launch selection from supported device language preferences, with English fallback.
- Persistent manual language selection and Use device language.
- Arabic right-to-left configuration, mirrored directional icons, and navigation accessibility labels.
- Audio-track controls on the watch page and in Audio options.

Fixed and changed:

- Preferred the extractor's original-audio role before bitrate.
- Preferred unlabelled audio over explicitly dubbed audio when original metadata is absent.
- Matched containers within the selected track for video playback, downloads, and audio-only playback.
- Avoided uncontrolled combined-stream audio fallbacks when multiple tracks and controlled split streams are available.
- Preserved position and playback state when switching tracks.
- Retained explicit per-video choices in memory for the running process.
- Kept interface language separate from content language, region, captions, and soundtrack selection.
- Preserved stable preference/navigation identifiers while translating labels.
- Kept supplied titles, names, and comments in their original language.
- Translated app-owned counters and rating labels separately.
- Added content-language and region choices without changing saved defaults.

### 0.6.1 - Android Back navigation

Fixed:

- Kept bounded section history so Back returns to the previous section.
- Restored prior search query/channel and settings category.
- Ignored refreshes and repeated selections when recording visits.
- Preserved navigation history across Activity recreation.
- Applied launch destinations only on initial creation.
- Handled Android 13+ system Back alongside older Back behavior.
- Returned from playlist contents to the playlist list with system or toolbar Back.
- Preserved the opened playlist across recreation.
- Retained normal task/activity Back behavior after section history is exhausted.

### 0.6.0 - Avatars, screen-off audio, and transfer work

Added:

- An Audio tab for Saved videos and local/imported playlists.
- Public audio-only resolution and a Media3 background service.
- Media notification and lock-screen controls.
- Shuffle, repeat, seeking, previous/next, and retry.
- A 15/30/60/120-minute sleep timer.
- Listen on watch pages and Audio on local playlists.
- Service-side playlist loading by database ID.
- Channel pictures in cards, subscriptions, and watch headers.
- Author pictures in comments and replies.
- A bounded seven-day channel-art cache, shared image-request deduplication, and recycled-row guards.
- Progressive CDN chunking, 15-120-second buffer budgets, and 1-3 download connections.
- Transfer-rate/remaining-time reporting and sanitized playback diagnostics.

Fixed and changed:

- Downloaded audio/video through a shared bounded worker pool.
- Verified Content-Range and total lengths.
- Retried interrupted chunks and rejected changed or invalid ranges.
- Fell back to whole-file transfers when ranges are ignored.
- Cancelled active transfer connections together.
- Reserved temporary/destination storage and retained MP4 muxing.
- Removed partial outputs on handled failure/cancellation under the policy used in that release.
- Used bounded progressive playback requests with standard-stream fallback.
- Shared concurrent extraction of the same video.
- Skipped stale queued image/channel lookups.
- Deferred new automatic imports during active or buffering playback by default.
- Stopped the music queue when the local profile changes.
- Released service/player resources and respond to unplug/audio-focus changes.
- Scroll playlist actions horizontally on narrow displays.

### 0.5.0 - Shared collections and account imports

Added:

- Signed-in subscription imports into local subscriptions.
- Signed-in playlist imports into local playlists.
- Playlist continuation-page imports.
- Independent manual, launch-time, and interval controls.
- Preset and custom import intervals.
- Persistent Android scheduling.
- Optional unmetered-only importing.
- Progress, completion information, and cancellation.
- Merge and Mirror behavior.
- Per-account import ownership.
- Protection for locally edited imported playlists.
- Explicit permission to replace local edits on a later refresh.
- Toolbar and account-screen profile pictures.
- Background account-image refresh.
- Public YouTube/Google avatar-host support.
- A separate import coordinator and three bounded read workers.
- Schema 4 and migration support.

Fixed and changed:

- Replaced isolated account collection screens with shared local collections.
- Supported current playlist lockup layouts.
- Fixed signed-in playlist pagination.
- Matched imports to the selected account/channel.
- Bound requests and commits to a profile and session revision.
- Cancelled old-session work after sign-out or account/profile switching.
- Paused automatic imports after account-access rejection.
- Separated attempt times from successful completion times.
- Limited interval retries after failures.
- Preserved prior playlist copies when refresh fails.
- Allowed other playlist imports to complete after an individual failure.
- Prevented unrecognized empty layouts from authorizing deletion.
- Protected local-only data and other owners' imports during Mirror cleanup.
- Recycled subscription and playlist index rows.
- Loaded local playlist queues by database ID rather than oversized Intent payloads.
- Kept local-only and YouTube-and-local additions in one selection flow.
- Preserved existing local data during the database upgrade.

### 0.4.3 - Account verification and useful error messages

Changed and fixed:

- Replaced the old verification request with the current account-list request.
- Corrected channel-switcher request fields.
- Matched web context and client headers.
- Separated website page requests from authenticated API POST requests.
- Preserved the selected Google account slot and optional channel delegation.
- Captured cookies from the active YouTube host.
- Kept older encrypted cookie-only records readable.
- Addressed HTTP 400 verification failures while the website was already signed in.
- Distinguished website HTTP errors from native verification errors.

Removed and simplified:

- Removed the persistent session blurb and inline error footer.
- Used dismissible verification-error dialogs.
- Renamed the account-window action to Use this account.
- Returned to the native app after successful verification.
- Added a brief success toast.

### 0.4.2 - Account-page rendering compatibility

Added and changed:

- Defaulted the account WebView to software compatibility rendering.
- Kept native video playback accelerated.
- Added a live hardware/software rendering selector.
- Preserved page and cookies while changing rendering mode.
- Showed WebView version, drawing mode, display size/density, and text zoom.
- Allowed copying sanitized display diagnostics.

### 0.4.1 - Sign-in loops, session persistence, and page sizing

Changed and fixed:

- Removed automatic sign-in reloads after YouTube landing pages.
- Allowed authenticated landing pages to finish loading.
- Preserved browser cookies and page storage for the same local profile.
- Restored account-page state after Activity recreation.
- Cleared browser state after browser-profile changes or explicit session removal.
- Enabled mobile viewport metadata.
- Disabled overview shrinking.
- Enabled pinch zoom and account-page text sizing.
- Added the Google account chooser.
- Enabled account-window cross-site cookies.
- Allowed scoped consent and cookie-handoff routes.
- Added a bounded redirect-loop guard and explicit retry.
- Handled renderer loss without automatically reloading.

### 0.4.0 - Major interface rework

Added:

- Icon-based bottom navigation.
- Compact search controls.
- Horizontally scrolling topic chips.
- Standard 16:9 thumbnails and duration badges.
- Horizontal compact cards.
- Per-video options.
- Controls over the video and automatic hiding during playback.
- A player-options menu.
- A native comments panel and watch-page preview.
- Categorized settings.
- Cleaner library, playlist, account, and sign-in screens.
- Signed-out, saved-but-unverified, and verified account states.

Fixed:

- Corrected the account entry that opened a public channel named "account."
- Normalized old account/channel entry links.
- Stopped treating page titles as native account identity.
- Cleared old verification when cookies are replaced.
- Started refreshed playback after retry.
- Prevented older rating callbacks from replacing newer results.

Removed from the main layout:

- Large solid bottom-tab blocks.
- The fixed browsing footer.
- Separated playback transport rows beneath the video.
- Always-visible codec and stream details.
- The oversized multi-row action grid.
- Nested inline comment scrolling.

### 0.3.0 - Native web sessions and expanded functionality

Added:

- In-app Google/YouTube account pages.
- Encrypted per-profile session storage.
- Native account verification, feed, reaction, subscription, comment, and playlist request paths.
- Comment composition and local drafts.
- Local playlist creation, renaming, reordering, deletion, and queues.
- Public playlist and channel search.
- Account playlist listing, creation, and additions.
- Related-video access.
- Returned YouTube Dislike estimates and an optional Invidious source.
- Rating source labels, timestamps, caching, and rate-limit backoff.
- Bounded network, media, account, rating, image, and database pools.
- Concurrency and cancellation checks.
- Bounded diagnostics.
- Parser, protocol, rating, and media-selection checks.

Playback changes:

- Defaulted to SurfaceView while retaining TextureView.
- Added AVC preference, codec selection, and decoder fallback.
- Added alternative-format fallback.
- Expanded playback to WebM and extracted HLS.
- Added visible loading, first-frame timeout, and playback errors.
- Refreshed expired links on retry.
- Matched supported subtitle formats to the player.
- Added fit, loop, autoplay, keep-awake, seeking, caption, and speed controls.

Interface and behavior changes:

- Loaded public comments independently of playback and sign-in.
- Recycled comment rows and limited loaded comments.
- Added font, scale, spacing, and button-radius controls.
- Added card-detail settings.
- Added content language, region, and Home-topic controls.
- Added configurable subscription destinations.
- Added rating-provider and network-policy settings.

Removed:

- External browser handoffs for web, account, and comment actions.
- Automatic fallback to an embedded ad-supported player.

### 0.2.1 - Startup crash fix

Fixed:

- The startup crash caused by requesting window controls before the decor existed.
- Startup ordering so content is installed before decor-dependent work.
- Deferred system-bar appearance changes until the root view is attached.
- Safe handling of a missing window controller.
- Preservation of existing inset handling.

### 0.2.0 - Native playback and a useful local library

Added:

- Native Media3 playback.
- Public extraction through NewPipeExtractor.
- Public MP4 playback, including separate audio/video tracks.
- Native quality selection, seeking, speed, fullscreen, and supported captions.
- MP4 downloads through Android's file picker.
- Separate-track downloading and muxing.
- Foreground progress and cancellation.
- Continued downloads after leaving the player.
- Cleanup of handled download failures and cancellations.
- Local profiles with separate Saved videos, history, and subscriptions.
- Preservation of the original Default-profile library.
- Local channel subscriptions, browsing, and removal.
- Google Takeout subscription CSV import.
- Native public comments, replies, and pagination.
- Dark-gray, tone, accent, button-shape, compact-card, and launcher-icon controls.

Changed and fixed:

- Replaced API-key-dependent public data access with website extraction.
- Reworked navigation around Home, Search, Subs, Library, and Settings.
- Moved Saved and history into Library.
- Reworked window sizing, system/keyboard insets, and unused lower-screen space.
- Used current window bounds rather than fixed device-DPI assumptions.
- Handled rotation, folding, keyboard changes, and split-window sizing.
- Kept extraction, images, storage, and downloads off the UI thread.

Removed:

- The earlier iframe playback path.
- Personal API-key setup and stored key preferences.
- Terms of Service and privacy-policy entries from Settings.

### 0.1.0 - Initial implementation

Added:

- The initial Java Android project.
- Basic navigation and search.
- API-backed public data access.
- Official embedded playback.
- Local Saved videos and history.
- Startup-screen selection.
- Saved-list sorting and queue groundwork.
- Appearance controls.
- Local channel filtering and short-video filtering groundwork.
- The crayon launcher identity.

</details>

## Licensing

I offer my original, independently distributed work under my [No Faults Software License](https://github.com/ZoKLav/no_fault_license).

The current NewPipe-based application is distributed under GPL-3.0-or-later. Third-party components retain their own licenses.
