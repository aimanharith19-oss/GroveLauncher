# Canopy (formerly Grove Launcher)

An open-source Android home screen. It re-creates **Nova Launcher**'s features and blends in a **Microsoft Launcher-style feed**.
It has no trackers and no ads. It only goes online for web tabs you add to the feed yourself.

* Licence: GNU GPL v3.0 or later (see `LICENSE`, `NOTICE`). All original code. Nova and Microsoft Launcher are closed source, so no code from either is included.
* Android 12+ (API 31), targets Android 17 (API 37)
* About 150 KB. The only dependency is the Android framework.

## Home screen
- Pages with an adjustable grid (3–8 columns, 3–9 rows), icon size, label size, and labels on or off.
- **Page transitions**: slide, cube, card stack, zoom, rotate and flip. **Infinite scroll** is optional, and the wallpaper scrolls with the pages.
- Drag and drop. Drop one app on another to make a **folder**, and drag apps out again. Folders and apps can be renamed.
- **Widgets**: add and move them, and **resize by dragging handles** (long-press → Resize). Optionally let widgets **overlap** each other.
- **Pinned shortcuts** from other apps, and long-press **app shortcuts**.
- **Icon packs** (ADW/Nova `appfilter.xml`). **Icon shapes** (circle, squircle, rounded, teardrop, square), plus reshaping of legacy square icons.
- **Notification badges**, shown as dots or numbers.
- **Swipe actions on icons**: swipe up on a home icon to open a second app.
- **Gestures** for swipe up/down, two-finger swipe up/down, double-tap and pinch. Actions include the drawer, search, notifications, quick settings, lock screen, recents, power menu, the feed and settings.
- **Lock desktop**, hide status bar, and a search bar at the top, above the dock, or hidden (also from long-press on empty home → Hide search bar).
- Back up and restore your layout and settings.

### Animations
- One quick, soft motion for everything. **Reduce motion** turns movement into short fades.
- Plus an animation speed setting (50–200%) and a haptics on/off switch.

### Dock (Microsoft Launcher-style)
- Swipe the dock up to expand it. You get **quick toggles** (Wi‑Fi, Internet, Bluetooth, torch, auto-rotate, Do Not Disturb, lock, settings), a **brightness slider** and a **second row of apps**.

### What's new in 2.1.9
- Web tab icons always stay in the feed's strip. The x closes only the page (dimmed name = closed); tap the icon to open it again where you were. To take an icon away: hold it > Remove from the feed.
- No website is opened by itself when Canopy starts: only when you tap its icon.
- Settings > Web tabs when you leave: new choice "Close pages, keep their icons". "Keep tabs running" is switched off once by this update.
- A tab playing behind the home screen is no longer drawn, and the player notification is only updated on a real change.
- Notes card: notes are light previews and only the one you tap becomes a text field; Scrigno is asked off the main thread. The feed also redraws once when you come home, not twice. (Both were most of the lag report.)
- No text field in the feed takes the cursor by itself (its blinking redrew the screen twice a second).
- "Record lag" is off after this update and ends by itself after a day.
- Settings > Battery use starts from zero with each version and shows the processor time and frames for home, feed, websites and drawer.

### What's new in 2.1.8
- Battery: silent looping videos in web tabs no longer count as playing, so the tab is frozen when you leave. With the media volume at zero nothing is kept playing either.
- Battery: Android no longer wakes Canopy for ongoing notifications (VPN, downloads, players). Notification dots are counted when you come home, not after every notification.
- Battery: the feed, the app list and the Bastion card no longer update while you're in other apps or the screen is off.
- Battery: a web tab opened at start-up is frozen again when the feed isn't open.
- Settings > Battery use also shows which part of Canopy used the processor.

### What's new in 2.1.7
- The New note shortcut opens the small note pop-up again and the note stays in the notification shade, also with Scrigno installed (it only opened Scrigno). The note is still saved in Scrigno.
- "Show in notifications" on a feed note is done by Canopy itself; editing the note in Scrigno updates the notification.
- A note written while Scrigno doesn't answer is kept in Canopy and moved over later; it used to be lost.
- If Canopy's notifications are turned off, it says so when you save a note.

### What's new in 2.1.6
- Home screen showing only the wallpaper after leaving an app (an Android bug with launchers other than the phone's own): go home twice and Canopy brings itself back; clearing the app from recents is no longer needed.
- To make it less likely, Canopy no longer uses its own window animation for returning home, and no longer changes its window on every return.
- The report in Settings now records what Android did to the home screen when this happens.

### What's new in 2.1.5
- Swiping up opens the app drawer again after leaving an app. A drag that Android never reported as finished, or a page still sliding when the app opened, left the home screen ignoring swipes until Canopy was closed.
- Leaving the home screen now finishes anything halfway (page slide, drag, drawer, search, folder), so you always come back to a working home.

### What's new in 2.1.4
- Tapping a song you played in Mosaic plays it (Canopy searched for the title and artist together, which Mosaic never found). The top song and top artist on the Mosaic stats card can be tapped too.
- The Mosaic stats card shows its last numbers at once and keeps them, with the reason, when Mosaic can't answer. It is only redrawn when something changed.
- Waiting for Mosaic to start no longer holds up the app list and home screen.

### What's new in 2.1.3
- Mosaic stats card: read again when you come back to the feed (it kept saying "open Mosaic once, then come back"), asked a second time when Mosaic was still asleep, and it tells the real reason if it fails.
- Mosaic stats card: no empty Comics and Books tiles any more (they moved to Folio), and switching the period quickly can't show the wrong one.
- Your music: videos played in Mosaic are no longer counted as songs (ones already counted are removed), and long mixes or songs without an artist from Mosaic now count.
- Your music: the cover shows as soon as the player sends it, instead of the app's icon.

### What's new in 2.1.2
- Folders open on the first tap: a finger that rolls a little, or rests a bit longer, still counts as a tap.
- A tap is no longer lost when the home screen refreshes its icons at that moment; the refresh waits for your finger.
- The home screen takes taps at once while the app drawer or search is still closing.
- A second quick tap no longer closes a folder that is still opening, and the opening animation always plays.

### What's new in 2.1.1
- Swiping the app drawer down no longer stutters: its whole list was rebuilt at the moment you let go. That now happens only when needed, after the drawer is gone.
- While you pull, the drawer moves as one cached picture and the home screen fades back in under your finger.
- A quick flick down closes the drawer (it used to bounce back), the drawer no longer jumps when the pull starts, and a second finger can't leave it half open.

### What's new in 2.1.0
- The classic Canopy design is back. The black 2.0.0 design, the 120 looks, the look picker and homepacks are gone.
- Low memory: when Android closed a web tab's process, the whole launcher crashed with it. Now only that page is loaded again.
- Every rebuild of the home screen kept the old one in memory because of open web tabs. It is let go now.
- The home layout is saved in order, checked, and has a backup copy: a damaged file no longer gives an empty home screen.
- Notes and tasks leave Canopy only once Scrigno really has them; a failed edit is tried again.
- Restoring a backup checks the file before replacing anything.
- Widgets and icons no longer vanish while their app is being updated; widgets of a deleted page are really removed.
- Paused player notification no longer stays behind; a closed tab no longer brings it back; the pop-up player survives a home rebuild.
- Notification badges are counted once per burst, and slow downloads no longer hold up the app list (less lag and battery).
- Settings stay on their page after a theme change; dark-mode times apply at once; cancelling the accent picker changes nothing; hidden apps of a paused work profile stay hidden.
- Home closes the page editor; folding or turning the phone right after start is no longer missed; page effects no longer swing wrongly after changing the transition.
- Note pop-up stays above the keyboard and keeps a new note when the phone is turned. Torch toggle knows when the torch is already on.
- Unused code and icons removed.

### What's new in 2.0.0 — black
- **A new interface from the ground up.** Pure black, white text, a hairline between things, everything edge to edge. No cards, rounded boxes, tints, glass or blur, on any screen: home, app drawer, folders, search, feed, long-press menu, widget picker, home screen editor, notes, settings and every dialog.
- Long-press menus and dialogs are sheets as wide as the screen that rise from the bottom, within thumb reach.
- Folders open as a black page with a large name and large icons.
- Feed: today's date in large type, then plain sections across the full width.
- Settings: a plain list in large type, no icons.
- New app icon: a white round tree on black.
- **Home is black too.** Settings › Home screen › Show wallpaper brings your wallpaper back (choosing one from the long-press menu turns it on).
- **Fixed: the home screen was rebuilt every time you came back from an app** (since 1.79.0, the battery log triggered it). That cost memory, battery and speed.
- Removed: looks and homepacks, Magazine style, light and dark themes, accent colours, background, opacity and blur settings, folder and label colours, the feed's picture and quotes.
- Removed the "set wallpaper" permission: Canopy no longer sets wallpapers itself.

### What's new in 1.84.1
- **Opening a folder no longer runs Canopy out of memory.** The first folder, feed or drawer opened read your full-size wallpaper on the screen's thread to blur it, and Android then kept that copy (tens of MB) inside Canopy. Now it's read in the background, shrunk, and Android's copy is let go straight away.
- **Canopy gives memory back when Android runs short.** Hidden web tabs close (they reload when you open them) and the wallpaper copy is dropped, so Android doesn't kill Canopy and make it start from scratch when you come home.
- **Folders:** the name no longer grabs the keyboard when a folder opens (tap the name or the pencil to rename). Closing a folder you didn't rename no longer rebuilds every home page.

### What's new in 1.84.0
- **Magazine style (Flipboard look).** Turn it on in Settings › Appearance › Magazine style, or pick it under Looks › Magazine.
  - **Home:** a cover with your wallpaper as the cover photo, a red masthead, the time as the headline, your greeting and Up next and Now playing under red and white rules, plus a white dock strip.
  - **Everywhere else:** square cards and buttons in a paper-white, black and red palette that the feed, app drawer, folders and settings all follow.
  - **Folders:** open with a red cover holding the folder's name.
  - **Animations:** pages flip and apps open like blinds.
  - **Turning it off** goes back to Classic.

### What's new in 1.83.3
- **The Notes card is a scrolling box.** All your notes are in it, and the box is never taller than about half the screen. Drag up or down inside it to scroll your notes. At its top or bottom, the feed scrolls on, and a sideways swipe still changes pages. The notes in your notification shade come first. "Show all" and "Clear all" are gone.

### What's new in 1.83.2
- **The Notes card stays short.** It shows 3 notes (the ones in your notification shade first), with "Show all N notes" to expand it and "Open Scrigno" for everything. Long notes scroll inside their box instead of stretching the feed. "Clear all" is hidden when your notes live in Scrigno, so 20+ notes can't be wiped by one tap.

### What's new in 1.83.1
- **Open folders follow the launcher's light or dark theme.** The sheet and the dimmed screen behind it are dark in dark theme and light in light theme. The custom open-folder background colour option is removed, and the opacity slider stays.

### What's new in 1.83.0
- **New folder design.** An open folder is now one big rounded sheet in the middle of the screen that grows out of the folder icon. At the top is its name (tap it or the pencil to rename) with the number of apps under it. Icons are bigger (58 dp) with clearer labels, and they no longer shrink with the home screen icon size. Columns adapt to how many apps it holds (2, 3 or 4), and the setting Folder columns still lets you pick.

### What's new in 1.82.1
- **Grove Guard is now called Bastion** everywhere in Canopy: the feed card, settings, the web tabs' block page and messages. It still connects to the same app.

### What's new in 1.82.0
- **Scrigno replaces Jot.** The feed's notes and tasks, the Quick Settings note tile and "Open in Scrigno" now use Scrigno. Jot support is removed. Without Scrigno, notes and tasks stay in the launcher itself.

### What's new in 1.81.1
- **Feed web tabs load first time again.** A tab frozen to save battery while you were in an app could stay frozen when you came back to the feed, so pages stalled half-loaded and needed several refreshes. Tabs now wake as soon as the feed shows, and loading, reloading or going back always wakes the tab first.

### What's new in 1.81.0
- **Looks** (Settings › Appearance › Looks & homepacks): 120 looks to switch whenever you like. 20 originals (Bento, Words only, Orbit, Live tiles, Terminal, Brutalist, Morning paper, Neon night…) plus 100 made from popular colour themes (Catppuccin, Nord, Dracula, Gruvbox, Tokyo Night, Solarized, Monokai Pro, Rosé Pine, Kanagawa, Everforest, One Dark, Ayu, GitHub) on 24 layouts. Four layouts are new, after other launchers' ideas: Info list, Dot matrix, Start menu, Widget column. Classic keeps your own pages of icons and widgets.
- **Everything follows the look.** The feed, app drawer and settings take its colours and font, so the whole launcher matches.
- **Homepacks**, like Buzz Launcher's: save your whole look (style, colours, icons, grid, animations, wallpaper and, if you want, your home screen icons) as a .canopylook file, share it, import one and apply it.
- **Animations:** 19 page transitions (adds Cross-fade, Depth, Accordion, Tablet, Inside cube, Spin, Rotate up, Carousel, Parallax, Card throw, Flip up, Blow up and Tilt) and 18 app-opening animations (Settings › Appearance › App opening).

### What's new in 1.80.0 — simpler settings
- The Mosaic page, its video player and photo viewer are removed (Mosaic itself is the place for them). The Mosaic stats card in the feed stays.
- Settings: 8 sections instead of 12 — Home screen (dock included), App drawer, Feed (web tabs included), Appearance (look & feel and animations together), Gestures, Search, Notifications, System (backup, app lock, battery use, lag and crash reports, privacy, licences).
- Duplicates combined into one row each: icon labels (home, dock, drawer), hide the status bar (home, drawer, feed), feed cards, what search also finds, the web tabs' background behaviour (was two settings), ad blocking (was two switches), accent colour (switch + picker), tabs & folders, the screen-lock helper (accessibility or Shizuku).
- Shorter names everywhere; rarely used options sit behind "More options" in each section (search still finds them all).
- Every quietly ignored error in the launcher (117 places) is now logged instead. SpotBugs at its strictest: 0 reports.

### What's new in 1.79.2
- Mosaic page: swiping up no longer opens the app drawer there (nor swiping down the notification shade, nor pinching), so the page scrolls normally — same as the feed.

### What's new in 1.79.1 — Mosaic page loads fast
- The Mosaic page shows what it showed last time at once (kept on the phone, even after a restart), then quietly refreshes only what changed.
- It starts asking Mosaic as soon as you begin swiping toward it; the home page arrives in three parts (music, videos, reading), each shown as soon as it's ready.
- Music lists (playlists, albums, artists, songs) are also kept, so they open instantly.
- Needs the matching Mosaic update (answers from memory, never waits long for the comics database).

### What's new in 1.79.0 — Mosaic page, battery
- **Mosaic page**: swipe past your last home page (the side away from the feed) for Mosaic in Canopy's own style, with tabs:
  - **Home**: now playing, speed dial, continue watching, continue reading, recently played, new for you, recently added videos, rediscover.
  - **Music**: playlists and mixes, albums, artists, songs (with shuffle) — music plays in Mosaic in the background.
  - **Videos**: continue watching, TV shows (episodes by season), movies, music videos, shorts, others.
  - **Photos**: all your photos; tap for full screen (swipe for the next, double-tap to zoom, swipe down to close).
  - **Comics**: continue reading and your library (open in Mosaic). **Books**: library, updates, history, browse, downloads. **Stats**: today, month, year, all time.
  - Settings > Mosaic page turns it off. Needs the matching Mosaic update.
- **Canopy's own video player** for Mosaic's videos: portrait or landscape (turn the phone or tap rotate), picture-in-picture when you leave, next episode plays on, and it starts where you stopped — in Canopy or Mosaic.
- The Media tab is gone from the feed; your music card is back in the feed.
- **Battery**:
  - Web tabs: only the tab on screen runs; the rest are paused, and all are frozen as soon as you leave Canopy (a playing video or song is spared). They used to keep running for 2 minutes, and every tab woke up whenever the feed opened.
  - The accessibility helper (for lock-screen gestures) no longer receives any events from other apps.
  - The lag recorder (if on) stops completely when you leave the home screen.
  - New Settings > Battery use: how much processor time Canopy used on screen and in the background, and what woke it while you were in other apps — with a Share button.

### What's new in 1.78.1
- Media tab: the chip is just a round picture of what's playing (song cover or video frame), with no name.
- Your music moved from the feed into the Media tab, in the same style: now playing from any app (Spotify, YouTube Music, Mosaic…) with controls, then On repeat (covers) and Top artists (photos) as rows of tiles. The Media tab is always there, Mosaic or not.
- With a Mosaic from before the Media tab, the tab says to update Mosaic instead of showing empty cards.
- Screen time card: app icons show at full size again.

### What's new in 1.78.0 — Media tab, and the name Canopy
- **Media tab** in the feed, right after Feed (shown when Mosaic is installed):
  - **Now playing**: the song and the video playing in Mosaic, with cover / video frame and play, pause, next and previous. Tap the song to open Mosaic's player.
  - **TV shows**: every show in Mosaic with its poster, seasons and episode count. Tap to open the show in Mosaic.
  - **Movies**: every movie with its poster and year. Tap to open it in Mosaic; hold to play it straight away.
  - Posters load in the background and are kept while Canopy runs; the tab only follows Mosaic while it's open.
- The launcher is now called **Canopy** everywhere (same app: it updates in place and keeps your home screen). GroveMedia is shown as Mosaic, Grove Notes as Jot.
- The notification spreadsheet moves from Documents/Grove to Documents/Canopy on its next save.

### What's new in 1.77.0 — SpotBugs clean with no filter
- The exclusion list is gone: all ~380 reports it hid are now fixed in the code. Scan at max effort, lowest threshold: 0 reports.
- Errors are caught by their exact type instead of a blanket catch, and every handled error is logged (debug log) instead of silently dropped.
- Every file delete, rename and folder create is checked and logged if it fails.
- Shared state (current activity, media service, notes, lag monitor, picture-in-picture) is changed only through synchronized setters.
- Layout and view casts are checked before use, so an unexpected view can no longer crash the launcher.
- 58 listeners, sorters and drawables no longer hold a hidden reference to their screen (less memory kept alive).
- Fields and methods are no more visible than they need to be; float comparisons and integer divisions corrected.

### What's new in 1.76.3 — SpotBugs clean
- Removed ~150 lines of dead code (unused methods, fields and variables, and the old flyout menu branch).
- Every file the launcher writes or reads (crash log, music, notification and web history, notification spreadsheet) is now always closed, even when something fails.
- Text case changes name their locale; one shared random generator.
- `tools/spotbugs.sh` runs the scan; `tools/spotbugs-exclude.xml` lists, with reasons, the Android patterns that are deliberate. Result: 0 reports.

### What's new in 1.76.2 — SpotBugs scan
- Fixed (found by SpotBugs): two rare crashes when a name's hash was the lowest possible number (icon-pack backgrounds, settings icon tones); the home layout and backup restore now always close their files, even when a write fails; web-link checks no longer depend on the phone's language.
- Cleanups: unused code and a duplicated message removed. Remaining SpotBugs notes are style (empty catch blocks on purpose, anonymous classes, Android-style public fields), not bugs.

### What's new in 1.76.1
- Fixed: the app drawer's Icon size setting did nothing (the drawer reused icons made at the old size).

### What's new in 1.76.0
- Edit icon & name from the home screen now changes it on the home screen only; tick "Also in the app drawer" to change it everywhere. Edits from the drawer still apply everywhere.
- Settings › Home screen › "On top when they overlap": app icons or widgets drawn (and tapped) on top.
- Fixed loopholes: the feed now talks only to the real Grove Notes, GroveMedia, Grove Guard and Grove Browser (another app claiming their provider names could receive your notes and tasks or feed fake data); web pages can no longer crash the launcher with an oversized artwork or site icon, or pass file access through app links; hidden apps no longer show inside drawer folders; drawer shortcuts can't be edited when the layout is locked.
- Fixed: a malformed swipe-up action could crash the home screen.

### What's new in 1.75.2
- App shortcuts on the home screen and in the drawer: "Edit icon & name" — rename them and change their icon (icon pack, an image, or back to default). The same name and icon show in both places.
- Long-press options show their names under the icons, with Edit first, so "Edit / rename" is easy to find.

### What's new in 1.75.1 — smoother feed
- The feed slides and hinges as one GPU picture (it was re-drawn every frame with a page-sized shadow); websites still move live.
- The dock, search bar and page dots fade on GPU layers while the feed opens, and hide once it's fully open.
- The wallpaper blur behind the feed switches on once (early in the swipe) instead of in three steps, each a window update.
- Switching feed tabs slides on a GPU layer; several rebuild requests in a row now rebuild the cards once.

### What's new in 1.75.0
- Linked with the new Grove Notes app: when it is installed, the feed's Notes and Tasks cards show and edit Grove Notes' notes and tasks, and Grove Notes keeps notes in the notification shade. The launcher's own notes and tasks move over once. Checklists open in Grove Notes. The Quick Settings note tile opens Grove Notes.

### What's new in 1.74.15 — battery
- Notification history spreadsheet is rebuilt at most every 6 hours (it was rebuilt on almost every new notification). Export now is always up to date.
- A notification that keeps changing (timer, download %) saves the history once a minute instead of every 1.5 s.
- The feed's music card only refreshes when the song, player or play/pause changes (players report many times a second, and each report rebuilt the card, even with the screen off).
- Lag recording: its watcher stops completely when recording is off (it woke every 30 ms forever) and idles while the launcher is in the background.

### What's new in 1.74.14
- Feed music card: small one-colour icons of the apps you play music in most (last 30 days) sit beside "On repeat"; tap one to open it.

### What's new in 1.74.13
- App menu: ⋮ now shows all the other options (the menu reopens with every option). Before, the extra rows were cut off by the menu's size.

### What's new in 1.74.12
- Notes: deleting always asks first. In the feed, Delete moved from the trash icon beside the bell into the note's ⋮ menu. The notification no longer has a Delete button (open Edit, where Delete sits on the far left, away from Done).

### What's new in 1.74.11
- Drawer search button: uses its own copy of the chosen app's icon, so it no longer shrinks into a corner when the app list draws the same icon.

### What's new in 1.74.10
- Drawer: the tab bar comes back after a search (since 1.74.0 it stayed hidden).
- Drawer search button: an app shortcut's icon fills the button (it could show tiny).

### What's new in 1.74.9
- Drawer search box: shows a new short motivational line each time you open the drawer, always one line that fits the box.

### What's new in 1.74.8
- Icon pack picker: every icon can be chosen, including the first one (taps are now handled by the grid itself).

### What's new in 1.74.7
- Notification history spreadsheet: one file only. It made a new "Notification history (n).xlsx" on every save when an older copy from a previous install existed; now it reuses its own file and deletes extra copies it made.

### What's new in 1.74.6
- Drawer search bar button: hold it to choose what it opens — Gemini, any app, or any app shortcut. It shows that app's or shortcut's icon.

### What's new in 1.74.5
- Drawer search bar: the mic is gone; the search icon is now a Gemini button that opens the Gemini overlay (as when holding power), or the Gemini app.

### What's new in 1.74.4
- Drawer search fold: the tab row slides up smoothly with the bar (it jumped and flickered for a frame at the start and end), and the tabs glide aside for the search icon instead of snapping to new widths.

### What's new in 1.74.3
- Note notifications: a one-line note shows its text once (it was shown as both title and body).

### What's new in 1.74.2
- Feed music card: song covers and artist photos now also come from any player showing the same song, and are looked up online (Deezer, then iTunes) when no player or GroveMedia has one. Found pictures are kept on the phone; a miss is retried after a week.
- Feed media card: when GroveMedia's stats can't be read, the card says why. GroveMedia is now declared in the launcher's package queries.

### What's new in 1.74.1
- Drawer: scrolling down folds the search bar into a search icon beside the tabs; back at the top the full bar returns. The list doesn't jump when it folds.

### What's new in 1.74.0
- Drawer tab bar rewritten: the pill is drawn from the selected tab's live size every frame, so it can no longer be cut off or left at an old size.
- Tabs that fit share the bar's width through layout weights (no second layout pass after showing).
- Tab change no longer rebuilds anything when it lands: the next tab's list, already built and on screen, is swapped in as the real list. The tab bar is only rebuilt when tabs are added, renamed or removed.
- Both lists slide on GPU layers.

### What's new in 1.73.3
- Feed music card: album covers next to your "On repeat" songs and artist photos for "Top artists" (from GroveMedia, else the artist's top song cover).
- Feed music card: the "Clear history" link is gone.
- Drawer tabs: the selected pill always fills its tab (it was stuck at the tab's small width after the tabs stretched).

### What's new in 1.73.2
- App drawer tabs no longer stutter: the next tab's list is built the moment your finger touches the tab (before anything moves), the pill and the lists then move with nothing else running, and the real list is swapped in only after the pill has settled. Before, building and swapping lists happened in the middle of the animation, freezing the pill.
- The pill's overshoot no longer gets cut off square at the first / last tab.

### What's new in 1.73.1
- Tab animation (app drawer and feed): the moving pill is no longer hidden behind the neighbouring tabs' pills while it travels; the resting pills are drawn underneath it, so it slides cleanly over them.

### What's new in 1.73.0 — Pixel Launcher app drawer
- The drawer is a sheet in your wallpaper's surface colour with rounded top corners.
- Search bar always at the top ("Search your phone and more", voice, ⋮ drawer menu inside it).
- Your tabs are equal-width pills right under the search bar (like Pixel's Personal / Work); hidden when there's only one tab.
- Suggested apps row with a line under it, then all apps A–Z. No bottom bar any more.

### What's new in 1.72.0 — tidy settings
- Every option is now on its own page: label colour / shadow on Home screen; drawer text colour, opacity and status bar on App drawer; feed darkness, cards and status bar on Feed; page transition on Animations; no more duplicates.
- Each page shows only the few options you use; the rest sit behind one "More options" row (search still finds everything).
- Shorter names, tips removed.
- Lag fixes from your report: the music sessions list, the crash-report read and the icon-pack name lookup no longer run on the main thread / on every rebuild.

### What's new in 1.71.3
- Fixed: search boxes everywhere (settings, icon picker, …) were a dark accent blob with unreadable text; they're light pills again.
- Status bar icons follow Android: white on a dark background, dark on a light one, separately for home (wallpaper), app drawer and feed.
- Long-press menu: Android 12 style again (each shortcut its own pill). The option icons are cut down to one small pill with the 4 most used (App info, Uninstall/Remove, Edit…) plus "More", which opens the rest in place.
- Settings redone, minimal: a plain title, the categories as one simple list with line icons and no descriptions, setting rows without icons, neighbouring rows in one quiet rounded panel with thin lines, small accent section names.

### What's new in 1.71.2
- App drawer bottom bar no longer slides sideways when you pick the first or last tab: the tabs shrink to fit so all of them are always fully visible (it only scrolls if there are really too many), and the edge fade that ate the end tabs is gone.

### What's new in 1.71.1
- Stutter fixes when changing pages: the home page behind the feed fades as one cached picture (hardware layer) instead of re-drawing every frame; the feed no longer fades its whole page (with web pages) every frame; page alphas are no longer set twice per frame by two pieces of code fighting each other; the wallpaper blur changes in 3 steps instead of every few pixels (each change was a window update).
- App drawer bar: the current tab is a filled accent pill; the bar sits on a soft fade into the drawer colour, so app names never show through it.
- Water-like tab pill: its front edge rushes ahead on a quick spring and the back edge follows on a slow one, so it stretches thin like a drop and pulls together with a small wobble.

### What's new in 1.71.0 — Material You (Material 3 Expressive)
- Glass is gone: the whole launcher uses solid Material You tonal surfaces with colours from your wallpaper (cards, menus, dialogs, search, dock, settings). A new wallpaper brings new colours. Look & feel > "Use your own accent colour" if you prefer a fixed one.
- New motion: Material 3 Expressive physical springs (damping / stiffness, small natural overshoot) for opening, menus, dialogs, tabs and presses.
- App drawer bottom bar like the feed: every tab is its own pill; the current tab is the tonal accent pill that springs between tabs.
- Settings: Android 16-style grouped tiles (2dp apart, big round ends), solid background, large dialog titles, tonal + filled pill buttons.

### What's new in 1.70.8
- Feed tabs: the open tab is always marked with the solid pill again, also inside a group and for app tabs (the group's glass was covering it).

### What's new in 1.70.7
- Feed top bar: no single shared bar any more; every tab, group and + is its own glass pill, the open tab a solid pill.

### What's new in 1.70.6
- Feed tabs: a website on its own always shows its name; only websites in a group show as icons.

### What's new in 1.70.5
- Feed tab bar stays on the left.

### What's new in 1.70.4
- Feed background choice is back (Dark blur with its darkness slider, White blur, Plain colour, Material You), with the drawer-style glass cards and tab bar from 1.70.3 on top of it.

### What's new in 1.70.3
- The feed now looks exactly like the app drawer: the same background colour and opacity over the blurred wallpaper, the same text colours, glass cards and the same glass tab bar. (Settings > Feed > Background is gone; Look & feel > background opacity sets both.)
- App drawer and feed tab bars are clipped to a pill: tabs scroll inside it and never stick out square at the ends.

### What's new in 1.70.2
- App drawer: search is a round glass icon in the bottom bar again (search icon, tabs, ⋮); tap it to open the search bar.
- Feed tab bar (at the top) now has exactly the app drawer's design: a glass strip with the current tab as a solid pill, no rings or grey chips.

### What's new in 1.70.1
- Feed tabs are back at the top, as before 1.70.0.
- Feed cards use the app drawer's colour (and follow its opacity setting). The feed background is unchanged.

### What's new in 1.70.0
- Feed follows the app drawer's design: its tabs (Feed, websites, groups) sit in a glass bar at the bottom, in thumb reach, and the current tab is a solid pill that springs between tabs.

### What's new in 1.69.2
- Feed web tabs: the address bar is solid frosted glass, readable over any page (it was washed out white). Feed tab chips and the Add widget / Edit feed buttons use proper glass too.

### What's new in 1.69.1
- Fixed: tapping things in the feed (e.g. the GroveMedia period chips) rebuilt the whole launcher, jumping away from the feed and dropping the wallpaper blur.
- The feed is kept as it is when apps are installed or updated (it no longer jumps back to its first tab / top), and the blur is re-applied after any rebuild.

### What's new in 1.69.0 — Pixel-style app drawer
- Big "Search your phone and more" pill always open at the top, with voice and the drawer menu (⋮) inside it.
- Suggested apps row at the top of All, with a thin line under it, then all apps A–Z.
- Tabs float in a glass bar at the bottom (thumb reach); the current tab is a solid pill that springs between tabs. They step aside while you search or select apps.

### What's new in 1.68.3
- Note pop-up is a solid frosted panel (the feed no longer shows through the text), with the background blurred and dimmed more.

### What's new in 1.68.2
- Fixed: the Glass options (and the rest of Look & feel) didn't show in Settings > Look & feel.

### What's new in 1.68.1
- Feed and app drawer show only your blurred wallpaper behind them: home icons and widgets fade away.
- Feed text is readable on a dark background (white text on the dark tint, even in light mode).
- Settings > Look & feel > Glass: text on feed & drawer (automatic / white / black), feed background darkness, drawer background opacity, glass card strength, menu & pop-up glass strength.

### What's new in 1.68.0 — Liquid Glass
- New look everywhere: see-through frosted glass panels with a bright rim and shine over your wallpaper (dock, search bar, app drawer, feed cards, menus, dialogs, settings).
- New motion: one spring for everything (quick start, small natural overshoot, settles), like iPhone. Menus pop out of the icon you pressed, dialogs spring in over a blurred background, the drawer rises as a glass sheet.
- Drawer and feed tabs: a bright glass bubble springs between tabs and swells a little as it travels.
- Settings: big bold title, glass search, iPhone-style grouped glass lists with colour icon tiles and chevrons.
- Removed: the Groveguard (Windows 11) style, Material You colours, the old animation styles (Calm / Bouncy / Classic) and the stretchy pill. Settings > Animations > Reduce motion gives short fades instead.

### What's new in 1.67.0
- GroveMedia card shows pictures: your top song with its album cover and your top artist with their photo (needs the latest GroveMedia).
- Notes like NotiNotes: as many notes as you want, each a small card inside the Notes card. Each can sit in the notification shade (Edit, New note, Delete buttons); editing in either place updates both. New note from the Quick Settings tile too. Clear all notes.
- To-do: delete single tasks (x) and Clear all tasks.

### What's new in 1.66.2
- Uninstalled apps leave nothing behind: their icons and shortcuts are removed from home, the dock, home folders, drawer folders, drawer tabs and drawer shortcuts.
- Moving an app to a drawer tab is a real move: it shows only in that tab (not in All, the frequent row or another tab).
- New signing key (the old one was lost): uninstall the old version once before installing. Back up first in Settings > Backup.

### What's new in 1.66.1
- Groveguard look, more tinted: backgrounds, cards, outlines and text boxes take a tint of your accent colour.
- App drawer and feed tabs use Groveguard's selector bar: a short accent line under the current tab (it stretches as it moves), current tab in bold white.
- Drawer search box has Groveguard's accent line along the bottom.

### What's new in 1.66.0
- New default look that follows Groveguard (Windows 11 / Fluent): Mica background, layered cards with a hairline border, coloured icon badges, Fluent switches, buttons and text boxes, Groveguard's green accent.
- Settings: Groveguard-style page title, one card per category and per setting, chevrons on rows that open something.
- App drawer: Fluent search box, tab pill and selection bar. Feed: layered cards with sentence-case titles.
- Long-press menus are one Windows 11 flyout; all dialogs use Groveguard's dialog (Fluent buttons side by side).
- Settings > Look & feel > Style switches back to Material You; Accent colour offers Groveguard's colours.

### What's new in 1.65.4
- Stretchy tab pill (app drawer and feed): the pill stretches toward the new tab, then shrinks into it, also while you swipe.

### What's new in 1.65.3
- App drawer tab swipe rebuilt: the next tab is now a real, fully built list (icons, widgets and the frequent row) that slides in right beside the current one and follows your finger, instead of a picture swapped in at the end. No blank frames, no fade, no jump when it lands.

### What's new in 1.65.2
- App drawer tab swipe never goes blank: the next tab (including tabs with widgets) is always drawn and slides in beside the current one, instead of fading out to an empty drawer first.

### What's new in 1.65.1
- **Drawer tab swipe slides the real next tab in, every time**: while the drawer sits open the launcher quietly draws each tab once in the background, so even the first swipe to a tab shows its apps sliding in beside your finger (before, a tab you hadn't opened yet just faded in). When the swipe lands, the picture stays on top while the real list is built underneath and then melts away, so there's no pop or jump at the end. Pictures are sharper too.

### What's new in 1.65.0
- **GroveMedia stats card** in the feed (needs the latest GroveMedia): your total time on music, videos, comics and books for today, this month, this year or all time, split in a bar, with plays / watched / chapters / books and the top song, video, comic and book. Tap it to open GroveMedia. Add or move it in Edit feed.

### What's new in 1.64.0
- **Groveguard card shows what it blocked** (needs Groveguard 2.3+): DNS lookups blocked today (and out of how many, with the share and the all-time total), the 4 busiest block lists with bars, and the apps the firewall has cut off from the internet. Tap the numbers to open Groveguard on DNS protection, the block lists or the firewall. It updates by itself while the card is on screen.

### What's new in 1.63.6
- **Drawer tab change eases in and out**: the list and the pill now start gently and slow down gently over about half a second, instead of leaping most of the way in the first few frames and then creeping into place.

### What's new in 1.63.5
- **Drawer tab swipe is calm**: the list now glides to the next tab evenly (300–460 ms) instead of snapping in ~120 ms, never overshoots, and a tab you haven't opened yet cross-fades in instead of sliding twice (which looked like a bounce). The pill uses the same even glide.

### What's new in 1.63.4
- **Feed web tabs no longer go blank when you switch between them**: the slide-and-fade added in 1.59 made the page (a WebView) draw blank for seconds on some phones. Web pages now appear at once (the feed cards still slide in), and a page put back on screen is woken up and repainted.

### What's new in 1.63.3
- **No more freezes from music (lag report)**: the launcher asked the playing app about its song, play state and audio type on the main thread whenever anything changed — on this phone a single question took up to 1.5 s. It now keeps what the player tells it in its own notifications and asks only once, off the main thread.
- The feed's music and notification cards are rebuilt only while they're on screen and only when something actually changed (each rebuild cost 100–400 ms), and notification icons are drawn once as small pictures.
- Saving web cookies when you leave the home screen runs in the background (was ~230 ms).

### What's new in 1.63.2
- **Smoother (from the lag report)**: most remaining stutters were frames waiting 100–570 ms on the graphics chip, caused by the launcher blurring the home screen's icons, dock and search bar itself (and redoing the dock / search-bar blur on every frame while the feed slid in). That extra blur is now off by default; the wallpaper is still blurred by Android's own window blur, which costs the launcher nothing. Turn it back on in Settings > *Also blur the home screen icons*.
- The first web tab no longer freezes the screen while Android loads its web engine: it is loaded once, early, when the phone is idle.

### What's new in 1.63.1
- The tab pill (drawer and feed) glides more slowly (560 ms).
- The *Background* button at the end of the feed is gone (choose it in Settings > Feed > Background).

### What's new in 1.63.0
- **App drawer background**: Settings > App drawer > *Background*: Material You (default) or *Same as the feed* (dark blur, white blur, a plain colour or Material You — whatever the feed uses; it changes with it). *Background opacity* now goes all the way down to 0% for a see-through drawer over the blurred wallpaper. Text and labels switch to light or dark so they stay readable on the chosen background.

### What's new in 1.62.1
- **Drawer tabs sized to the screen**: tab text, padding and height scale with the screen width (smaller on compact phones, bigger on large phones, foldables and tablets), and when all tabs fit they share the strip's width equally, spanning the screen like a segmented bar.

### What's new in 1.62.0
- **Tab pill that really glides** (drawer and feed): the highlight is now one pill that belongs to the tab strip, not a background on each tab, so it can't flash or skip when the tabs are rebuilt. It glides and stretches to the tab you pick, follows your finger while you swipe between drawer tabs, and carries on smoothly if you change your mind mid-way. In the feed it is a ring that glides between tabs, app tabs and the icons inside groups.

### What's new in 1.61.2
- **Split screen: no more empty dark half**. Android doesn't draw the wallpaper behind apps in split screen, so Grove (home screen or settings) showed as a blank dark half. In split screen they now get a solid Material You background, and the home screen opens its app list so you can pick the second app.

### What's new in 1.61.1
- **Blank home screen after Recents fixed**: 1.60 rebuilt the home screen on every window-size report, and some phones send those while Recents is open, so it kept rebuilding and showed only the wallpaper. Now it rebuilds only for a real change of shape (fold / unfold, split screen, or a rotation with rotation turned on).

### What's new in 1.61.0
- **Calm animations (new default)**: smooth Material 3 motion everywhere — quick to start, a long gentle settle, never bouncing past where it stops. The drawer, folders, menus, page swipes, icon presses, the feed and the dock all use it. The springy style is still there as *Bouncy* (Settings > Animation style); phones on the old springy default are switched to Calm once.

### What's new in 1.60.0
**Tablets, foldables, landscape and split screen** (following Material 3's adaptive-layout guidance: window size classes at 600 / 840 dp)
- **Big screens use the room**: on a tablet or an unfolded foldable the home grid defaults to 6 × 5 with roomier sides; the dock and search bar stay a comfortable width, centred; the app drawer gets more columns (about one per 105 dp, its own pinch setting for wide windows) with the search bar and tabs kept to a readable width; the feed becomes two columns of cards (840 dp+) or a centred column (600–840 dp).
- **Rotation**: on by default on tablets and foldables (Settings > *Allow home screen rotation*). Rotating, folding or unfolding rebuilds the home screen for the new shape, instead of stretching the old one. A full-screen video waits until it's closed.
- **Split screen / multi-window**: when the home screen shares the screen with another app, it opens the app list as a picker and the app you choose opens in that half. Long-press any app > *Open in split screen* to start one beside what's running.

### What's new in 1.59.0
- **YouTube-style tabs** in the app drawer and the feed: the highlighted pill slides (and stretches) from one tab to the next instead of jumping, and the page slides in from that side. In the drawer, swiping left / right now drags the list with your finger, with the next tab sliding in beside it, and the pill follows the swipe.

### What's new in 1.58.1
- **Drawer (and feed, menus) follow a new wallpaper's Material You colours**: the launcher kept its colours cached, so after changing wallpaper the drawer stayed in the old colours until a restart. It now notices the system's new palette and rebuilds with it.

### What's new in 1.58.0
- **Undo remove**: removing a widget, app or folder from the home screen shows an *Undo* bar for 7 seconds; tap it and it comes back exactly where it was — a widget keeps its setup, because it is only released after the bar goes away.

### What's new in 1.57.1
- *Stretch to screen edge* is now second in the widget's long-press menu (under Resize) and also works for freely placed widgets.

### What's new in 1.57.0
- **Widgets to the screen edge**: long-press a widget > *Stretch to screen edge*. Where it touches the left or right column it now reaches all the way to the edge of the screen (no side margin, no widget padding). *Back inside the margins* undoes it.

### What's new in 1.56.1
- **The stutter, found and fixed (thanks to the lag report)**: a notification that changes every second (a countdown, stopwatch or download) was saved as a new history entry each second, and each one rebuilt the feed's notification list — 200 rows, icons included — taking 250–1000 ms on the main thread, every second. Now such updates replace the entry in place, the list is only rebuilt when something new arrives and the feed is on screen, it shows the latest 30, and app icons are loaded once.

### What's new in 1.56.0
- **Lag report**: Settings > *Record lag* times every job on the launcher's main thread; any that takes 50 ms or more (a visible stutter) is kept with what was running and where it was stuck. *Share lag report* sends the list, so a stutter can be fixed exactly instead of guessed.
- **Smoother swipe to the feed**: the home page is no longer re-blurred on every frame while the feed slides in; the blur is applied once it's fully open.

### What's new in 1.55.8
- **Feed cards use exactly the app drawer's colour** (same Material You tone as the drawer background).

### What's new in 1.55.7
- **Feed cards softer**: the card colour is now the drawer's own soft card tone (solid), not the stronger tint.

### What's new in 1.55.6
- **Feed cards are solid Material You colour** (the wallpaper's secondary tone, same family as the drawer) instead of a see-through card that turned grey over the dark wallpaper.

### What's new in 1.55.5
- **Feed now really switches to the Material You look** (the drawer's peach/wallpaper colour with matching cards): everyone is moved once more from "Dark blur" to Material You; change it back in Feed > Background if you prefer.

### What's new in 1.55.4
- **Feed has the same design as the app drawer**: the Material You feed background is the drawer's own colour and opacity, and its cards use the drawer's card colour.

### What's new in 1.55.3
- **Feed cards, buttons and bars follow Material You**: they are now tinted with your wallpaper colours (before, light mode showed near-white cards).

### What's new in 1.55.2
- **Feed follows Material You** by default (Feed > Background > Material You); phones that still had the old dark default are switched once, and you can pick another background any time.
- **Icon pack picker**: the first icon can be chosen (the search box no longer grabs focus and opens the keyboard when the picker opens).
- **Drawer tabs on small phones**: all tabs use the same text weight, are a little tighter, and the strip keeps its place when you pick another tab.
- **Smoother launcher after leaving an app**: widget updates, web tabs and the feed refresh now start about a second after you return (and wait for a drawer slide to finish), the status bar is set once, and the drawer slides on a hardware layer.

### What's new in 1.55.1
- **Crash on start fixed** (Integer cannot be cast to Long): a restored backup wrote some saved times as plain numbers. Backups now keep each value's type, and the launcher repairs such values on its own, so an already-affected phone starts again without clearing data.

### What's new in 1.55.0
- **Back up everything**: *Back up everything* now saves one .zip with settings, home layout, **song history**, notification history and archive, website history, feed cards, usage and custom icons. Restore reads it back (and still reads old .json backups); the launcher restarts itself after a full restore.
- **Better on small phones (under 6.5\")**: icons and dock are 10% smaller, default grid is 5 rows with 11 sp labels, and the search bar is slimmer with a one-line label. Your own settings still win.

### What's new in 1.54.5
- **Smoother swipe to the app drawer**: the home-screen blur and the drawer's grid rebuild now wait until the slide has finished instead of running during it.

### What's new in 1.54.4
- **App drawer (and menus, settings) now visibly follow Material You**: backgrounds and cards use your wallpaper's colour tint instead of near-grey.

### What's new in 1.54.3
- **Feed background follows Material You**: new *Material You* choice in Feed > Background (and the feed's background chooser) uses your wallpaper colours, light or dark.

### What's new in 1.54.2
- **Arrange in grid**: long-press an empty spot on the home screen > *Arrange in grid* to fill the gaps on that page (keeping the order) or sort its icons A–Z. Widgets and free-placed items stay where they are.

### What's new in 1.54.1
- **Back swipe fixed**: since the Android 17 target, Android stopped calling the launcher's back handler, so swiping back sent you home and left the browser blank. Back works again in the launcher, settings and pop-up player.

### What's new in 1.54.0
- **Built for Android 17, needs Android 12 or newer.** The minimum moves from Android 8 (API 26) to Android 12 (API 31) and the target from Android 14 to Android 17 (API 37).

### What's new in 1.53.6
- **Drawer tabs: the selected pill is always shown whole.** The scroll to the selected tab used to run before the strip had been laid out, so it never moved. It now waits for the layout, and only scrolls when the pill isn't already fully in view.

### What's new in 1.53.5
- **Drawer tabs scroll properly.** Tabs look as before (the slimmer pills are gone). The strip is now exactly as wide as its tabs, so you can always scroll to the last one and see it in full, and it jumps to the selected tab.

### What's new in 1.53.4
- **Drawer tabs: no more cut-off.** Tabs named with just an emoji or a letter or two get a slimmer pill, so more fit; the strip also has a little room at the end and scrolls to the selected tab.

### What's new in 1.53.3
- **The current drawer tab is never cut off.** When there are many tabs, the strip now scrolls so the selected one sits fully in view.

### What's new in 1.53.2
- **Fixes the bare strip at the top.** With the status bar hidden (feed and app drawer), a band of undimmed wallpaper showed above the content. The launcher now draws under the top of the screen at all times.

### What's new in 1.53.1
- **Status bar icons follow the screen.** Dark icons on a light screen and white icons on a dark one: on the home screen it follows your wallpaper, in the feed and app drawer it follows the theme.

### What's new in 1.53.0
- **The 3D wallpaper is gone.** The tilting wallpaper, its depth slider, the wallpaper subject layer and "put widget behind wallpaper subject" are removed, along with the permission prompt to read your wallpaper (the "All files access" permission is dropped too). Your wallpaper is drawn by the system as normal, which also makes dragging apps and widgets smoother.

### What's new in 1.52.8
- **Dragging an app or widget keeps up with your finger.** The 3D wallpaper's constant redrawing is paused while you drag, which was making the dragged item trail behind.

### What's new in 1.52.7
- **Icons and widgets lift faster.** The hold needed before an app or widget can be moved is now about 0.25 s (it was your phone's long-press delay, often 0.5 s). Scrolling past them still doesn't trigger it.

### What's new in 1.52.6
- **The feed keeps 3 days again.** Anything older than 3 days moves to `Documents/Grove/Notification history.xlsx` (the week limit in 1.52.0 is gone).

### What's new in 1.52.5
- **The notification spreadsheet now exists from the start.** It's created in `Documents/Grove/Notification history.xlsx` when the launcher starts (before, it appeared only once something was older than a week). Settings, under the notification history switch, has **Notification spreadsheet**: tap to save it now with everything so far, including the last 7 days.

### What's new in 1.52.4
- **App icons in the notification spreadsheet.** `Documents/Grove/Notification history.xlsx` now has an Icon column with each app's icon beside its notifications (the first 30,000 rows get icons).

### What's new in 1.52.3
- **Fixes a blank browser.** The feed's web tabs could stay frozen after the launcher restarted itself or a tab was opened while they were asleep. They are now always woken when the feed opens or a new tab is created.

### What's new in 1.52.2
- **The launcher clears its cache every week.** A little after start-up, once every 7 days, cached files (thumbnails, web page data, temporary files) are deleted. Your layout, settings, notifications and bookmarks are not touched.

### What's new in 1.52.1
- **Notification card is a scrollable list.** The feed's notification card now lists your notifications, newest first, with each app's icon beside it. Five show at a time and the list scrolls inside the card. Tap one to open it, long-press to copy, delete or see everything from that app, or tap the icon for that app's full list.

### What's new in 1.52.0
- **Notification history keeps one week; older ones go to a spreadsheet.** Anything older than 7 days is moved out of the feed into `Documents/Grove/Notification history.xlsx` (date & time, app, title, text, package), updated automatically and openable in any spreadsheet app. The "Keep history for" setting is gone.

### What's new in 1.51.2
- **Web tabs are frozen unless the feed is on screen.** Before, the feed's websites kept running scripts and ad filters behind the home screen and the app drawer, which could make the drawer hang and taps land late (opening apps by accident). Now they only run while you're looking at the feed; playing media is spared.

### What's new in 1.51.1
- **Crop handles fixed.** When a widget was cropped small, the four handles piled on top of each other and you couldn't drag it back out. They now sit just outside the frame, the nearest one is grabbed, and you can crop much smaller.

### What's new in 1.51.0
- **Crop widgets by dragging.** Long-press a widget → **Crop** (new crop icon). The handles now hide or bring back that side of the widget as you drag, like resizing, but the content stays where it is. A dashed line shows the whole widget. The sliders are gone.

### What's new in 1.50.1
- **Fixes the launcher freezing ("not responding") at start-up.** Nothing on the main thread waits for Grove Guard any more: its status card, page filters, history and controls are all fetched in the background.

### What's new in 1.50.0
- **Crop widgets.** Long-press a widget → **Crop** and slide how much to hide on the left, top, right and bottom (live preview, Reset to undo). Use just one part of a big widget, such as only the clock or only the search bar. The widget is drawn at full size and only the part left is shown, so it keeps working and keeps your crop.

### What's new in 1.49.1
- **Ad blocking is now only in Grove Guard.** Grove's own filter lists are gone (about 1.4 MB smaller), so Settings → Feed browser → "Block ads & trackers" asks Grove Guard. Without Grove Guard nothing is blocked. Lists, your rules and updates are in Grove Guard → web.
- **Website history in Grove Guard** (web → History) for pages opened in the feed's browser. Needs Grove Guard 1.6.1.
- **Notification history keeps 3 days at most.**

### What's new in 1.49
- **Groveguard web filtering**: with Groveguard installed, the feed browser asks Groveguard about every page and request — ad/tracker
  blocking (uBlock Origin / EasyList lists), 18+ lists, dangerous sites and your own allow/block rules are controlled and logged in
  Groveguard → web. Settings → Feed browser → "Use Groveguard for ad blocking & web protection" (on by default; Grove's own blocker
  is used without Groveguard).
- Groveguard feed card controls now use Groveguard's verified connection (works with Groveguard 1.2+, which refuses unsigned commands).

### What's new in 1.48.0
- **Windows Phone style removed completely** (the home style option, floating button, sliding home screens, app list, pivot tabs and its settings look). The launcher is back to one classic design.
- Faster: the colour palette is now built once instead of on every draw, and folder icons no longer read settings on every frame. Together with the earlier drawer fixes, scrolling and opening should be smoother.

### What's new in 1.47.1
- Windows Phone style, much further: the **app drawer is now a Windows Phone app list** (accent-tinted square tile with the icon, big light name beside it), and its **tabs are pivot headers** (big light lowercase, the current one bright, the others dim).
- The **feed** gets the accent-over-black tint all the way down, tinted tiles for cards with light lowercase titles, and pivot-style tabs. The home blur is off in this style.

### What's new in 1.47.0
- **Windows Phone style now redesigns the whole launcher**, following Grove Music and Grovebook: black with the accent glowing from the top, flat square shapes, light lowercase type, the 20 Windows Phone accent colours, and dark flat dialogs.
- **Settings** in Windows Phone style: a big "settings" title, a plain list of categories, plain text rows, square toggles, tilt-on-press and the "feather" slide-in. Switching home style reopens settings straight away in the new look.
- The app drawer, feed, folders and pop-ups follow the same black, flat, square look.

### What's new in 1.46.0
- **History** in the feed browser (tab menu → History): tap to open, Clear all.
- **Linked with Grove Browser**: bookmarks and history are shared both ways with Grove Browser (the Gecko / Firefox-engine browser). Nothing is deleted on either side. It syncs quietly while you use the launcher, or on demand in Settings. Needs the matching Grove Browser update.
- Tab menu → **Open in Grove Browser**; it is also offered in Settings → Open websites in. Grove can't carry the Gecko engine inside itself (it would be about 100 MB, with no trackers or extra dependencies being a rule here), so it hands pages to Grove Browser.

### What's new in 1.45.8
- Fixed the crash that stopped the launcher opening: the notification history could grow huge from one oversized notification and run the phone out of memory. Notification text is now capped, and an oversized history file is discarded.

### What's new in 1.45.7
- If Grove ever crashes, a crash screen now appears with the error, a Copy button, and options to reset the settings (or settings and home layout) so a crash can never lock you out of the launcher.

### What's new in 1.45.6
- App drawer scrolling is now fully smooth: the search bar uses a frosted tint instead of live blur, which re-drew the app list on every frame. Live blur is still available under Settings > App drawer if you want it.

### What's new in 1.45.5
- Smoother app drawer scrolling: the frosted search bar now only redraws the strip behind it instead of the whole app list on every frame.

### What's new in 1.45.4
- Fixed the app drawer animation freezing when you swipe into it. The home screen is no longer re-blurred on every frame (it is skipped on Windows Phone style), and the status bar change now waits until the animation finishes.

### What's new in 1.45.3
- Hardened what runs when you come back from an app (widgets, web tabs, wallpaper, feed, floating button, the keep-running service) so a failure in any of them can no longer take the launcher down.

### What's new in 1.45.2
- Fixed "Some settings couldn't be shown" (introduced by the new row icons).

### What's new in 1.45.1
- Every setting inside a category now has an icon, coloured like its category tile.

### What's new in 1.45.0
- Settings main page redesigned as a colourful two-column grid of tiles, with the search box on top.

### What's new in 1.44.4
- Much quicker return home: the home screen now fades in within a tenth of a second instead of Android's slow window animation, and wallpaper housekeeping waits until after the first frame.

### What's new in 1.44.3
- Coming back to the home screen from an app is quicker: widget updates, web tabs and the feed refresh now start just after the first frame instead of before it, and the status bar is no longer re-applied on every return.
- Keep Grove running now starts reliably after a phone restart (it is started when you open Grove).

### What's new in 1.44.2
- Swiping from the feed (browser) to the home screen now animates: the feed swings away on its right edge while shrinking and fading, as the home screen comes forward.

### What's new in 1.44.1
- Windows Phone style: the home screen is one seamless column that scrolls freely (no separate screens), opening the app list fades instead of sliding, the floating button is bottom right at home and bottom left in the app list, and this style keeps its own icons and widgets, separate from the classic home screen.

### What's new in 1.44.0
- **Dark mode**: follow the system, follow the time of day (you pick when it starts and ends), or always light / always dark. Settings pages and dialogs turn dark with it. The search box in Settings now shows readable text.
- **Status bar**: hide or show it separately on the home screen, the feed and the app drawer.
- **Free icons**: icons and folders can be placed anywhere and resized like widgets (Settings → Home screen, then long-press an icon → Move & resize freely).
- **Edit home screens**: zoom in with two fingers (or pick it for any gesture) to see every screen as a card. Add, delete, choose the main one, and tap a widget at the bottom to put it on the selected screen.
- **Folders**: choose the icon preview (grid, fan, stack, line) and how many columns the open folder has, on top of the existing colours and shape.
- **App lock**: fingerprint or face (PIN / pattern as backup) for Grove's settings, or for the whole launcher. While it is on, settings can't be opened from anywhere without unlocking.
- **Windows Phone style** (Settings → Home screen): screens slide down, swipe left for apps, swipe right to leave them, the feed stays on the right. A floating button opens the apps (swipe up on it opens an app of your choice) and moves to the bottom right inside the app list, where it goes home.
- **Feed browser**: typing words in the address box searches Google; icon-only tabs whose icon is kept on disk and never disappears while a page reloads; open websites in the feed, any installed browser or ask; send every download to a downloader app you choose; websites can be added to the home screen and put in folders; each tab remembers its last page; optional "Keep Grove running" so Android doesn't restart it (and tabs never reload).

### What's new in 1.43.1
- The feed browser refreshes itself after the app is installed/updated or the phone restarts: each web tab loads fresh from the internet (not an old cached copy) the first time it opens, and the tab you were on starts loading in the background right away.

### What's new in 1.43
- New name: **Grove Launcher** (was Canopy / 🌳🌲), matching Grove Guard and Grove Vault. Settings, gestures and badges are "Grove …" too. The package name stays `org.canopy.launcher` so this installs as an update and keeps your layout.
- New icon in the Grove family style: the Grove round tree inside a home, light mint on the Grove dark green (like Grove Guard's shield), with a themed-icon version.

### What's new in 1.42.2
- Favourites now also work in your own drawer tabs: favourite apps that are in a tab are pinned at its top, after the tab's folders.
- Folder icons no longer show a "+N" count of the apps inside; numbers on icons are only for notifications.

### What's new in 1.42.1
- Fixed: the icon-pack picker grid wasn't centred. Columns now have a fixed size and the spare width is spread evenly on both sides and between them.

### What's new in 1.42
- The antivirus card is now **Grove Guard** (your malware scanner + firewall app, `org.grove.guard`), replacing the Android Antivirus Project card. It reads Grove Guard's status live from `content://org.grove.guard.status/status` and shows: a one-line summary, a **Realtime scanning** switch (no notification needed — the status is on the feed), a **Firewall** switch (apps blocked / allow-list mode / profile, or "waiting for Shizuku"), web protection, signature count and last update, scan progress, and open threats (tap to review). Buttons: Scan, Update, Profile… (switch firewall profile), Open. Commands go to Grove Guard's `AutomationReceiver` (`org.grove.guard.REALTIME`, `.SCAN`, `.UPDATE`, `shizuwall.CONTROL`, `shizuwall.PROFILE`).

### What's new in 1.41
- New app name and icon to match the project: the app is now called **🌳🌲**, with a new original icon — a round-crowned tree beside an evergreen on a green hill, on a pale sky background.

### What's new in 1.40.1
- Renaming folders, shortcuts and drawer folders/tabs now uses the same design as *Edit icon & name*: the icon on top, the name under it, Save / Reset / Cancel.

### What's new in 1.40
- Feed: removed the Hypatia and ShizuWall cards. New **Android Antivirus** card for github.com/Sanjeet990/Android-Antivirus-Project (signature-based scanner): *Scan a file* hands a file to its scanner, *Open* opens it, and its alerts show on the card. If it isn't installed, the card links to its releases. No code from that project is included (it has no licence).

### What's new in 1.39
- Folder colours: choose the folder icon colour (default: accent) and the open folder's background colour and opacity — Settings > Look & feel (under Folder shape), or long-press any folder → *Folder colours*. Labels and the title switch to black or white to stay readable.

### What's new in 1.38.1
- Fixed: after searching in the icon-pack picker, tapping an icon picked the one below it. The keyboard closing made the dialog jump between your finger going down and up; the dialog now stays still, the keyboard closes as soon as you touch the icons, and each icon handles its own tap.

### What's new in 1.38
- Favourite apps in the drawer: long-press an app → *Add to favourites* and it's pinned at the top, right after the folders (then new apps, then the rest).
- Drawer folders in any tab: make a folder while you're in one of your own tabs and it lives in that tab (at the top, like in All). Deleting a tab moves its folders to All.
- Folders open like a chat bubble: the folder pops out of the icon you tapped, with a little tail pointing at it (above or below, whichever fits).
- No limit on folders: every app shows (up to 5 columns), scrolling only when a folder is taller than the screen.
- Folder icons pop more: glossy accent-tinted disc with a soft shadow and light rim, bigger previews, and a "+N" badge when there are more than 4 apps.
- Fixed: picking an icon from an icon pack could set a different icon (the list could shift under your finger while searching). Edited icons and names now show at once, and the same icon is used in the drawer, home screen, dock and folders.

### What's new in 1.37
- App drawer: folders are always at the top, then new apps (installed in the last 3 days and not opened yet, newest first, marked with a small dot), then everything else in your chosen order. The A–Z scroller gets a ★ for that top part.

### What's new in 1.36.2
- Websites show their name, not their address: tabs, the bar above a page and bookmarks read "Reddit", "YouTube Music", "Google News"… instead of reddit.com / https://… (names you gave a tab or bookmark are kept).

### What's new in 1.36.1
- "Your music" top artists shows up to 10 (scroll sideways).
- Fixed: in the notification history, *Open app*, *Clear app* and *Close* didn't respond. With a long list the dialog's own button bar could slide under the navigation bar; the buttons are now at the top of the dialog and the list scrolls in a limited height.

### What's new in 1.36
- Feed background options (Settings > Feed > Background): **Dark blur** (as before), **White blur** (the wallpaper blurred under a frosted white layer, with dark text) or **Plain colour** (pick a swatch or type #RRGGBB; text turns black or white to match, and the wallpaper isn't blurred, saving a little power).

### What's new in 1.36
- Feed background: a **Background** button at the bottom of the feed (next to *Edit feed*) picks Dark blur, White blur or a Plain colour (20 swatches or any #hex) — also in Settings > Feed. On phones where Android can't blur behind apps (setting off or unsupported), Canopy now blurs your wallpaper itself, so the blur really shows.
- "Your music" shows the top 3 songs and top 3 artists.
- Notification history is compact: one app icon per app with how many it sent; tap an icon to read all of that app's notifications in full (tap one to open it, long-press to copy or delete).

### What's new in 1.35.1
- Private DNS icons now show each provider's website icon (downloaded once from the provider's own site and cached; custom providers use their hostname's site, e.g. nextdns.io). Coloured initials show until it's downloaded or if the site can't be reached.
- Fixed: tapping things in the feed could throw you back to the home screen. Some feed cards save small settings, and the launcher rebuilt itself for them and started on the main page. Those settings no longer rebuild anything, and after any rebuild Canopy now stays on the page you were on.

### What's new in 1.35
- **Private DNS** card is back, compact: one scrollable row of round provider icons with short names (Off, Auto, AdGuard, AG Family, AG Plain, Cloudflare, CF Secure, CF Family, Google, Quad9, Quad9 Plain, OpenDNS, OD Family). Tap to switch; the one in use is ringed. **+ Add** saves your own provider (name + hostname, e.g. NextDNS); long-press an icon for details, or to remove one you added. Icons are initials in colour, no company logos. Needs Shizuku (Canopy asks once and grants itself WRITE_SECURE_SETTINGS) or a one-time `adb shell pm grant org.canopy.launcher android.permission.WRITE_SECURE_SETTINGS`. Provider list inspired by ADNS (github.com/eyalm2000/adns, MIT); no ADNS code is used.

### What's new in 1.33.2
- Fixed: the Bookmarks card never showed. An old check treated every feed id starting with "b" as a web page, so "bookmarks" was skipped (and moved into the browser tabs as a broken tab). The card is back at the top of the feed, and the stray tab is removed.

### What's new in 1.33.1
- Canopy is now licensed under the **GNU GPL v3.0 or later** (was Apache-2.0). `LICENSE` holds the full GPL text; every source file carries `SPDX-License-Identifier: GPL-3.0-or-later`. Third-party parts keep their own compatible licences (Material icons: Apache-2.0; Shizuku interop class: MIT; uBlock/EasyList filter lists: GPL-3.0 / CC BY-SA).

### What's new in 1.33
- **Notification history** feed card: every notification you get is kept — even after you dismiss it or tap *Clear all* in the shade. Grouped by day, filter by app, tap to open (the notification's own link while it's still available, otherwise the app), long-press to copy or delete. Chats keep each new message. Saved only in a file on the phone; kept 7 / 30 (default) / 90 days or forever (latest 2000) — Settings > Notification badges, where it can also be turned off.

### What's new in 1.32.1
- Removed Smartspacer support (the "+ Smartspacer" button, and its widget is taken out of the feed).

### What's new in 1.32
- **Hypatia** feed card (github.com/MaintainTeam/Hypatia, malware scanner): realtime-scanner status, its alerts (tap to open), *Open scanner* and *Scan a file* (pick a file, it's handed to Hypatia's scanner).
- **ShizuWall** feed card (github.com/AhmetCanArslan/ShizuWall, firewall): turn the firewall on/off and switch profiles through ShizuWall's documented automation broadcasts, see its alerts, open it.
- Both cards appear by themselves when the app is installed (show/hide in *Edit feed*). They talk to the apps only through Android intents/broadcasts and notifications — no code from these (GPL/AGPL) projects is included.

### What's new in 1.30.1
- "Your music" tracks music only: video apps (YouTube, Netflix, TikTok, Twitch…), browsers, video players and anything an app marks as a movie are ignored and no longer shown as "now playing". Videos counted by 1.29 are removed from the history.

### What's new in 1.30
- Pull to refresh in the feed browser: at the top of a page, drag down until the round arrow grows, let go and the page reloads. Works on sites that scroll an inner box (X, Reddit…) because the page reports whether the content under your finger is at its top; maps, games and drawing areas are left alone.

### What's new in 1.29
- Click-through widgets: long-press a home-screen widget → *Click-through* and taps/swipes pass to whatever is behind it (icons, or a KLWP live wallpaper). Long-press the same spot to get its menu back.
- New feed card **Your music**: what's playing now (with controls), your most played songs ("On repeat", last 30 days) and top artists — learned from the media sessions of any music app (needs notification access). A song counts after 30 s of playing. The history stays in a file on the phone; tap a song or artist to play it again in that app, or *Clear history*.

### What's new in 1.28
- Double-tap the home screen to lock (now the default). With [Shizuku](https://shizuku.rikka.app) running, Canopy locks through Shizuku (`input keyevent SLEEP` as the shell user) — no accessibility service needed; Canopy asks for Shizuku permission the first time. Without Shizuku it falls back to "Canopy gestures" (accessibility). Status and permission: Settings > Gestures > Shizuku.

### What's new in 1.27
- Removed the Niagara home screen style (and the "Home screen style" option). The home screen is the classic grid again; notification numbers and notifications in app menus stay.

### What's new in 1.26
- Niagara style is centred and has no app drawer: the home screen shows your favourites; scroll down and every app follows in one A–Z list over a dark tint. The A–Z letters jump through the list; Back / Home returns to the favourites; pull down at the top for notifications.
- Notification badges show the number by default, also next to app names in the Niagara style.
- Long-press an app to see its notifications at the top of its menu; tap one to open it (Settings > Notification badges; kept in memory only).
- Removed the iOS home screen style.

### What's new in 1.25 — Niagara style polish (Canopy's own implementation, no code or assets from other launchers)
- The letter list now pops up beside your thumb while you slide along the A–Z wave; the favourites fade back behind it, and it slides away 4 s after you let go.
- The latest notification shows as a small line under each favourite (toggle in Settings; needs notification access; kept in memory only).
- A glance line under the date: your next alarm (within 24 h) and the battery when charging or low.
- Motion: favourites drift in one after another and the clock settles each time you return home; letter rows slide in from the right with a springy letter heading. Respects "Minimal" animation style and Android's animation setting.

### What's new in 1.24 — home screen styles
- **Home screen style** (Settings > Home screen, or long-press the home screen): *Classic* grid, *Niagara* or *iOS*. The feed stays on the left in every style.
- **Niagara style**: big clock and date, your favourite apps as large names, and the A–Z wave on the right edge — slide along it to list every app with that letter. Add favourites from the drawer (long-press → Add to favourites, or drag an app onto home); long-press a favourite to move, edit or remove it. The app drawer becomes a single-column list with the A–Z wave.
- **iOS style**: 4 × 6 grid with labels, rounded-square icons, a frosted 4-app dock and a small "Search" pill above it.
- Settings now fill the whole screen, from under the status bar down under the navigation bar.
- Removed the app-open, icon-press and return-to-home animation options; Android's own animations play.

### What's new in 1.23 — battery
- Web tabs stay loaded (never closed or reloaded) but their scripts are frozen 2 minutes after you leave the home screen; anything playing, and the pop-up player, keep going. Settings > Feed browser > *Websites in the background* chooses: run 2 min then freeze (default) / keep running / freeze right away.
- 3D wallpaper: sensor at ~30 Hz instead of 50 Hz, nothing redrawn while the phone is still, sensor slows to ~5 Hz after a few still seconds, off while the drawer, feed or a folder covers home, and off in Battery Saver (toggle).
- Only home pages with widgets behind the wallpaper subject redraw as the wallpaper moves.
- The drawer's blurred header no longer re-blurs when the drawer is hidden.
- Feed cards rebuild at most once a minute when you return home.

### What's new in 1.22
- **App tabs in the feed are removed.** Android can't show another app inside the feed, so + only adds websites again.
- **Stronger uBlock Origin filtering** in web tabs:
  - Canopy now follows uBlock Origin's `!#include` sub-lists, like uBlock Origin does, so it gets all of uBlock filters 2020–2026, mobile and general.
  - It adds uBlock's and EasyList's **annoyance** lists.
  - It supports `:style()` rules and blocking by path.
- **Reddit stays in the browser:** the "use the app" prompts, bottom bars, app selectors and app-only content walls are hidden, and their scripts are blocked. Reddit's app prompt is told it was already shown (uBlock's own fix), and "Open in app" redirect links (`*.app.link`, OneLink) are stopped.

### What's new in 1.21
- **Feed browser**:
  - **✕ on each tab**.
  - **Tab groups like Chrome:** ⋮ → Add to group. A group shows as one pill of site icons side by side. Long-press the group to name it, ungroup it or close it.
  - **Pop-up pages:** a page that opens a new window (after you tap) opens as a tab grouped with the tab it came from.
  - **Bookmarks card:** tap a bookmark to open it in the feed browser, reusing that site's tab if one is open. Add pages from ⋮ → Bookmark this page, or with + Add bookmark.
  - **Feed widgets:** a new **Widget's own size** option, the same size as on your home screen.
  - The "+ Web tab" button under the cards is gone; use + in the tab strip.
- **Animations**:
  - Return-to-home plays after Android's own closing animation, so you can see it.
  - A quick tap shows the whole icon-press effect.
  - App-open plays after the press.
  - A page transition change applies at once.
  - Settings → Animations has a **Preview** and warns you if your phone has animations turned off. It also explains that page transitions need two or more home pages.
- **App drawer**: the search bar rests as a search icon next to the tabs, with ⋮ at the right edge. Tap the icon to search.
- **After installing**, the installer's "Open" button takes you to the home screen, not settings.
- **Settings** has the wallpaper showing through, blurred, like the feed.
- **KLWP and other live wallpapers**: page offsets count home pages only, one step per page, and taps on empty home-screen space are sent to the wallpaper so KLWP touch actions work. Canopy's 3D wallpaper turns itself off while a live wallpaper is set.

### What's new in 1.20
- **Pop-up player** (picture-in-picture): float a web tab's video in a small window over your other apps.
  - Start it from the **pop-up button** in the tab's toolbar, or **Pop-up player** in the media notification.
  - Only the video shows: Canopy asks the page to put just its video in full screen. If a site refuses, everything except the video is hidden.
  - The window has play/pause and back/forward buttons, can be moved and resized, and expands to full screen.
  - Close it and the page goes back to its tab.

### What's new in 1.19
- **Pop-up blocking** in web tabs:
  - Pages can't open windows on their own.
  - A link you tap that wants a new window opens as a new tab instead.
  - Ad redirects to blocked ad or tracker sites are stopped.
  - Pages can't launch other apps or the Play Store unless you tap something.
  - Sites can't use your camera, microphone or location.
  - You can turn this off in Settings → Feed browser.
- **Proper player notification** for videos and music in web tabs, like a music app or Netflix:
  - artwork, title and channel or artist
  - play/pause, previous/next (or skip 10 s back/forward), and a seek bar
  - controls on the lock screen and from headphone buttons
  - when paused, it stays with a Play button and can be swiped away

  It uses the information the site gives browsers, so YouTube, YouTube Music, Spotify Web and others show their real titles and artwork.

### What's new in 1.18
- **3D wallpaper**, on automatically for whatever wallpaper you set. Canopy draws your wallpaper slightly behind the screen and tilts it as you move your phone, with a soft spring. The icons float a little the other way, so the home screen has real depth.
  - **Turn it on:** Android 13+ only lets an app read your wallpaper through "All files access". Canopy asks once, and reads nothing but the wallpaper.
  - **When it updates:** change wallpaper and the 3D copy updates by itself.
  - **Live wallpapers** stay as they are.
  - **Settings → Look & feel:** 3D on or off, 3D depth, or a different picture just for 3D.
- **Widgets behind the wallpaper's subject** (like iOS depth wallpapers):
  1. Add a **wallpaper subject layer**: a transparent PNG of the person or object in your wallpaper. Most gallery apps make one ("Copy subject" or "Extract object").
  2. Long-press a widget → **Put behind wallpaper subject**.

  The subject now overlaps that widget, and it moves with the wallpaper as you tilt.
- The motion sensor runs only while the home screen is on screen.

### What's new in 1.17.2
- **Fixed: crash during background play.** The background-play service could be stopped before Android let it start, and Android treats that as a crash. It now starts as soon as something plays, stops itself safely, and shows the usual media notification with Stop.
- **Text follows the background.** Home labels, dock labels, the home search bar, the drag bar and the feed header turn near-black on light wallpapers and white on dark ones, and switch automatically when you change wallpaper. You can set this in Settings → Home label colour: Automatic, Always white or Always black. Dialogs and settings already follow their own light or dark background.

### What's new in 1.17
- **Feed browser**:
  - Videos **play automatically**.
  - Videos and music **keep playing in the background**, with a notification you can stop them from.
  - A video's **full-screen** button plays it full screen, sideways.
- **Ad & tracker blocking** in web tabs uses **uBlock Origin's filter lists** from GitHub: uBlock filters, EasyList, EasyPrivacy and Peter Lowe's list. A copy comes with the app, and Settings → Feed browser → **Update filter lists** downloads the latest. It blocks ad and tracker servers and hides known ad boxes. It's not the uBlock Origin extension itself, because Android's WebView can't run browser extensions, so ads served from a site's own servers (e.g. YouTube video ads) can still appear.
- **Feed header**: your picture and name (tap either to change them) plus a motivating line that changes each time you swipe to the feed. It replaces the clock and date.
- **Rename any tab by holding it**: All, Personal, Work, your own drawer tabs and the Feed tab.
- **Drawer widgets on any tab**: a widget you add goes on the tab you're looking at.
- **Shorter, smaller app menus**: compact pills of the same size everywhere. Widgets are no longer listed in the menu; add them from the widget page.
- **Fixes**:
  - The return-to-home animation and the other animation settings now work. The app-open animation also shows on the icon itself.
  - Text in "Edit app", rename and other dialogs is black on light dialogs, and white on dark ones.

### What's new in 1.16
- **The feed is now a browser with tabs.** The tab strip at the top shows **Feed** (your cards) and one tab per website.
  - **+** opens a new tab: X/Twitter, Reddit, YouTube, Instagram, Threads, Facebook, Google News or any address.
  - Each tab fills the page and has back, reload, the site's address (tap it to go somewhere else), start page, open in browser and ⋮.
  - Long-press a tab or use ⋮ to reload, change the start page, rename, move it left or right, or close it.
  - Tap the open tab to jump the page up. Back goes back inside the page.
  - Tabs keep their place and sign-ins. Web pages you added as cards in 1.15 become tabs automatically.
  - Swipes inside a website always go to the website, never the home screen. To leave, swipe on the tab strip or the toolbar, switch to the Feed tab, or press Home.

### What's new in 1.15
- **Web pages in the feed** (**+ Web page** at the bottom of the feed): put X/Twitter, Reddit, YouTube, Instagram, Threads, Facebook, Google News or any website in a feed card.
  - Sign in once and it stays signed in.
  - Scroll the page inside the card. Use back, start page and reload, open it **full screen**, or open it in your browser.
  - Change the address, rename the card or pick its height (⋮).
  - This is the only part of Canopy that uses the internet.
- App menus: every pill is the same width. A menu too long for the screen now scrolls.
- Widget previews (widget page and app menus): touch, hold a moment, then drag. A quick swipe scrolls the list again.

### What's new in 1.14
- **Remove apps from a tab**: in one of your own tabs, long-press an app → **Remove from "tab name"**. To remove several at once, use Select multiple apps → **Untab**. The apps go back to the All tab.
- **Android 12-style app menus**: every option is its own rounded pill with small gaps between them, grouped into shortcuts, widgets and app options.
  - App options (info, edit, add to home, tabs, folders, hide, uninstall…) are small icons side by side, up to 6 per pill, with more pills when needed. Long-press an icon to see its name.
  - The menu opens above the icon whenever there's room.

### What's new in 1.13
- **The search bar folds into an icon as you scroll** the drawer. It shrinks into a round search icon at the start of the tab row and comes back when you scroll to the top. Tap the icon to bring the bar back and start typing.

### What's new in 1.12
- **Fluent (acrylic) drawer header**: the search bar and tabs float over the app list. Apps scroll underneath and show through blurred and tinted, and a soft shadow appears once you scroll.
  - Blur needs Android 12+. Older versions get a frosted tint instead.
  - Search results scroll under the bar the same way.
  - Frequent apps now scroll with the list.
- **Fixed: swipe up right after coming back from the feed.** It was taken as a page swipe while the page was still settling.

### What's new in 1.11
- **Free widget placement on the home screen**: drag a widget anywhere, right up to the screen edges, with no grid snapping.
  - Resize mode: drag inside the frame to move the widget, or drag the handles to any size.
  - Turn this off in Settings → Home screen to snap widgets to the grid again.
- **Feed widgets show the app's name** (e.g. "Spotify") instead of the widget's name.
- **Bigger, centred drawer tabs**: the current tab is a soft accent pill.
- **Fixed**:
  - The drawer grid shrank after searching with the keyboard open.
  - Search results now show icons at the drawer's column size.
- **Fixed: dragging widgets out of an app's long-press menu.** The menu is now part of the launcher window, so the drag can start from it.
- **Review fixes**:
  - "Hide/Show search bar" now applies straight away.
  - Back closes an open menu first.
  - Opening an app from the search page closes the search page.
  - While you resize a widget, it's told its new size once you stop, not on every frame.
  - The drawer grid isn't rebuilt on every keystroke.

### What's new in 1.10
- **Swipe left or right in the app drawer to change tab**: All, Personal and Work, then your own tabs. The tab chip follows along.
- **Full-size drawer**:
  - The scroll bar is gone, and the A–Z scroller is off by default. You can turn it back on in Settings.
  - The app grid uses the full width and height of the screen.
- **Google-style search bar**: a rounded pill with the search icon, a clear button, a **microphone** and a **⋮ menu**, all inside it. The ⋮ menu replaces the old + and settings buttons and holds New tab, New folder, Select multiple apps, Add widget and Canopy settings.
- **Voice search and commands**: tap the mic and speak.
  - Say "open YouTube" to launch the app.
  - Say "call Ali" to find the contact.
  - Anything else is searched straight away.

  The phone's own speech recognizer does the listening. Canopy still has no internet permission and never handles the audio.

### What's new in 1.9
- **Results as you type, right under the drawer search bar.** You get apps, actions inside your other apps, saved shortcuts, contacts, phone settings, calendar events, a calculator, and one-tap searches in your browser, YouTube, YouTube Music and the Play Store.
  - Actions inside your apps are the apps' own shortcuts, such as "New message", "Navigate home" or "New incognito tab". Tap one to open it, or tap **+** to add it to the home screen or drawer.
- The home screen search bar shows the same live results. Turn off "actions inside your apps" in Settings → Search if you don't want them.

### What's new in 1.8
- **Drawer widgets work like home screen widgets.** Long-press a drawer widget, then:
  - drag it anywhere in the drawer
  - drag its handles to resize it
  - tap ✕ to remove it

  Apps reflow around the widget automatically as you move or resize it, and the drawer scrolls when you drag to the edge.
- **Lock drawer layout** (Settings → App drawer). Long-pressing an app then shows only its shortcuts and its widgets. Tabs, folders and widgets can't be changed.
- **Widgets in every app's long-press menu.** Tap a preview to add it, or drag it straight out onto a home screen page.
- **Drag from the widget page**: pull a widget up or down out of the page and drop it on the home screen. Tapping still adds it to the first free spot.

### What's new in 1.7
- **Universal search, Nova-style**: from the search bar, or the "Search apps" gesture. It covers:
  - apps, contacts (tap to open, or the call button), phone settings, calendar events and your shortcuts
  - a calculator
  - one-tap searches in your browser (Google, DuckDuckGo, Bing, Brave or Startpage), YouTube, YouTube Music, Play Store and Maps
  - recent searches

  Canopy still has no internet permission. Web searches open in those apps.
- **Widgets between apps in the drawer**: long-press an app → **Add widget here**, or use **+ → Add widget to drawer**. Long-press a drawer widget to move, resize (handles) or remove it.
- **Multi-select in the drawer**: long-press → **Select multiple apps**, then send them all to the **home screen**, a **tab** or a **folder**, or hide them.
- **Home screen animation options**: app open animation, icon press effect and return-to-home animation.
- The Android home gesture now always returns from the feed to your main home page.
- The feed no longer reloads while you slide to it. The scroll bar track line and the feed's privacy sentence are gone.

### What's new in 1.6
- Home screen grid up to **12 × 12**.
- **App shortcuts and browser shortcuts can live in the app drawer** as well as on the home screen. When a browser adds a page shortcut, Canopy asks Home screen, App drawer or Both. You can set a default in Settings → Home screen.
- **Stronger text contrast**: near-black text on light themes, white on dark.
- Settings, dialogs and switches **follow the phone's dark theme** and use the modern device-default (Material You) style on Android 10+. Settings rows are grouped into rounded cards, like Android 12+ settings.

### What's new in 1.5
- Settings are now organised into **categories, like Nova**, with a search box.
- The **widget page** is now full screen, like Nova: search, widgets grouped by app, previews and sizes.
- **App shortcuts on the home screen**: long-press an app and tap **+** next to a shortcut, or long-press empty space → **App shortcut**.
- **Depth effect**: the wallpaper blurs and dims behind the feed, drawer, folders and widget page (blur on supported Android 12+ devices, dim everywhere). The dock fades away when the feed opens.
- **Material You colours** on Android 12+.
- Apps you add to a drawer tab only show in that tab.
- A visible scroll position bar on the right of the drawer.
- Up and down swipes on the home screen no longer get mistaken for page swipes.

### Main home page
- Long-press an empty spot on any page → **Set as main home page**. Home returns there, and it's marked with a small square in the page dots. You can also set it in Settings → Home screen.

### App drawer
- **Your own tabs**: tap **+** → New tab, or long-press an app → Add to drawer tab. Long-press a tab to choose apps, rename, reorder or delete it.
- **Drawer folders**: tap **+** → New folder, or long-press an app → Move to drawer folder. Folders sit alphabetically among your apps.
- **Wave A–Z scroller** (optional, in Settings): drag along the right edge and the letters bulge out under your finger.
- Search by name, initials or package name. Press Enter to search your books.
- A–Z fast scroll and a row of your frequent apps. **Swipe down to close.**
- **Resizable grid**: columns, rows on screen and icon size in settings, or **pinch inside the drawer** to change columns.
- Sort A–Z, by most used or by newest installed.
- **Personal / Work** tabs when you have a work profile. Hidden apps.

### Feed: swipe right from home (Microsoft Launcher-style)
- Clock, date and greeting, followed by cards: **Agenda**, **To-do**, **Screen time**, **Most used apps**, **Notes**, **Device**.
- **Add widgets** to the feed with "+ Add widget". Resize them with ⋮ → Resize (Small, Medium, Large, Extra large).
- **Rearrange** with **Edit feed**: move cards up or down, show or hide built-in cards, remove widgets. You can also use ⋮ on any card.

### Edit icon & name (Nova-style)
- Long-press any app (home, dock, folder or drawer) → **Edit icon & name**.
- Rename the app, then tap the icon to choose one from **any installed icon pack** (searchable), **an image on your phone** (cropped to a square) or the default.
- **Reset** restores both. Changes apply everywhere.

## Privacy
No accounts, no analytics, no ads. Internet is used only by web tabs you add to the feed. See `PRIVACY.md` for the few optional permissions and what each one does.

## Build

**Android Studio:** open this folder and click Run. The project has Gradle files and no dependencies.

**Command line, no Gradle:** `./build.sh` uses `aapt2`, `javac`, `dx` and an APK signer. Point it at your tools:
```
ANDROID_JAR=…/platforms/android-34/android.jar AAPT2=…/aapt2 DX_JAR=…/dx.jar SIGNER=…/uber-apk-signer.jar ./build.sh
```
`build.sh` creates a local signing key (`release.keystore`) the first time it runs. That file is git-ignored on purpose.

## Install
1. Install the APK. Allow "install unknown apps" for your file manager if Android asks.
2. Press Home and choose **Canopy Launcher**, or open *Canopy Settings → Set Canopy as default home app*.
3. Optional:
   - *Canopy Settings → Notification badges → Notification access* turns on badges.
   - *Canopy Settings → Gestures → Canopy gestures* turns on lock screen and recents gestures.
