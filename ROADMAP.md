# LumaFin for Android phones, foldables and tablets: roadmap

The TV app (Android TV, Google TV and Fire TV) lives in its own repository,
[LumaFin-AndroidTV](https://github.com/bagodees/LumaFin-AndroidTV), with its own roadmap. This app was
started there on October 28, 2026 and moved here the same day so each app has its own code, releases and plans.

**Current version: 1.3 (alpha).** TV fixes stay first; this app runs alongside the TV versions.

## Ground rules

- It ships under the TV app's ID (`io.github.bagodees.lumafin`) as a separate phone and tablet build on the
  same store listing (decided October 28). Phone version codes start at 1,000,000,000 so they never clash
  with the TV app's; the last two digits are the alpha or beta number, and 99 for a final release.
  Never change the app ID once anything is uploaded.
- The build requires a touchscreen, so stores never offer it to a TV. On Amazon the TV build must stay
  targeted to Fire TV only once a Fire tablet build is added.
- `core/` (Seerr requests and Top Rated) and `design/` are copies of the same modules in LumaFin-AndroidTV.
  Change them in both repositories.
- Every screen follows the window's width: bottom tabs on phones and folded foldables, a side rail on
  unfolded foldables, the side menu on wide tablets.
- Test devices: the owner's Fire HD 10 (2021) and a friend's Galaxy Z Fold, plus phone, foldable, tablet
  and Fire HD emulators.

## 1.2 (alpha)

Status: 1.2.0 released on GitHub October 30, 2026 (alphas 1 to 3 before it). Play listing still to come.
From November 2 every LumaFin platform ships the same version number, so the next phone test build is
1.2.2-alpha.1 (version code 1,001,020,201), not 1.2.0-alpha.4.

1. [x] Shell: sign-in (server, users, password, Quick Connect), adaptive navigation, first Home rows. Checked October 28 on the foldable emulator (folded, unfolded, folding mid-use keeps the open tab) and a Fire HD 10 stand-in (Android 9, no Google services, portrait and landscape)
2. [x] Home and libraries: the TV app's rows, library grids (A-Z, Recently Added, Newest, Top Rated), My Requests, Trending and Upcoming; Seerr and Top Rated logic in the shared `core` module
3. [x] Details pages and the player: title pages with seasons, episodes, cast and More Like This; touch controls, audio and subtitle choices, resume and progress reporting, next episode, picture-in-picture, and a converted stream when a device can't decode a file
4. [x] Search (with Seerr titles not in the library), Seerr title pages and requests, settings (autoplay, Seerr rows)
5. [x] Foldable and tablet polish: info beside the episode list on wide screens, tabletop video mode on a half-folded foldable
6. [x] Downloads and casting, picked by the owner October 28: downloads in original quality or a smaller converted copy (1080p, 720p, 480p), single titles or a whole season, a Downloads tab, offline playback with resume points sent to the server once back online, and Wi-Fi only by default. "Play on" sends a title to a Chromecast (Jellyfin's Cast receiver; needs Google Play services, so not on Fire tablets) or another Jellyfin app signed in to the same user, with remote controls in a bar above the tabs. Checked on the foldable emulator and on a friend's Galaxy Z Fold. Not yet checked on a real Chromecast
7. [ ] Play listing and closed testing, with the owner's approval. Release build checked October 28; listing draft in [docs/play-listing-draft.md](docs/play-listing-draft.md)
8. [x] Crash reports from GitHub test builds, approved by the owner October 29 along with LumaFin's crash server: crashes, freezes (ANR) and system kills go to the `android-phone` project on crash.getlumafin.com, with the same ntfy alert as the TV app. Server addresses, IP addresses and tokens are removed first and devices are told apart only by a random id. A crash is saved first and sent on the next start if it couldn't go right away. Only builds made with `-Plumafin.testBuild=true` (and an alpha or beta version) send anything; store builds send nothing until the privacy policy and store data-safety answers cover it. Checked on the phone emulator

### Fixed

- [x] Play on listed other users' devices for server admins; it now lists only the signed-in user's own devices (October 28)
- [x] My Requests could show an "Unknown" card with no artwork when SeerrFin sends a request without its title or images. Those requests now take the title, year and artwork from Seerr's details for the title. Brought over from the TV app's shared `core` on November 2; not yet checked on a device or released

## 1.3

Every LumaFin platform ships 1.3 together. The accent color was added on November 7 at the owner's request,
ahead of the remaining 1.2 items (an approved exception to the roadmap order).

Status: all six items built, unit-tested and checked on the phone emulator (December 22). 1.3.0-alpha.1
(version code 1,001,030,001) was built locally on November 8, 1.3.0-alpha.2 (1,001,030,002) on December 22
after a pre-release test pass, 1.3.0-alpha.3 (1,001,030,003) the same day after the two-user checks, and
1.3.0-alpha.4 (1,001,030,004) with a sign-out confirmation, and 1.3.0-alpha.5 (1,001,030,005) after the
player checks on a second account; none is published. The December 22 pass also brought these fixes:

- Home opens faster: it shows the last rows at once from a saved copy, then fills in row by row (debug build,
  emulator: about 3.7–4.6 s to a full Home before, 1.7–2.1 s after)
- Home catches up after you watch something, and picks up rows turned on or off in Settings
- Open pages survive a dark-mode or other system change, and the player takes a new title while in
  picture-in-picture
- The setup guide, tour and full-page screens no longer let taps through to the screen underneath
- Small touch-ups: "1 try left" on the PIN pad, "Users on this device", Who's watching sits lower, and the
  Fits tonight Until list opens on the time picked last
- Add user (Settings > Sign-in and users) starts on the server already in use, under the heading "Add a user"
- Subtitle tracks that share a language get their own names ("English", "English (UK)", "Spanish (Castilian)")
  instead of two that read the same, for streaming and downloads
- The player keeps its exact spot when Android rebuilds it (a font-size change, or coming back after Android
  closed the app) instead of going back to an older resume point, and dark mode no longer rebuilds it
- An episode whose converted stream gets stuck in its last moments now counts as finished, so autoplay and
  "2 episodes fit" go on to the next episode instead of showing an error and closing
- Signing out asks first ("Sign out Sam?", Cancel focused), the same on phone, tablet and foldable

1. [x] Accent color ([TV #90](https://github.com/bagodees/LumaFin-AndroidTV/issues/90)), matching the TV app: LumaFin cyan (default), Violet, Mint, Amber or Rose, picked with swatches in Settings and kept for each Jellyfin user on the device. The accent shows on buttons, chips, navigation, progress and seek bars, badges, switches and highlighted text, and the backgrounds, panels, cards and grey text take its hue at the same darkness (cyan keeps the original navy). Selected stays purple, or cyan with Violet. No backup or sync yet; the phone app doesn't have them. Not decided: swatches in first-run setup. Checked on the phone emulator November 7
2. [x] "Fits tonight" ([TV #87](https://github.com/bagodees/LumaFin-AndroidTV/issues/87)), the TV design the owner approved, with the same picking rules: a "Fits tonight" button at the top of Home opens time choices (30 min to 3 hours, or "Until" a time in 15-minute steps, remembered per user) and up to 12 titles in three groups (finish what you started, your next episode, something new) with the reason and the time each would end. Tap plays ("2 episodes fit" plays exactly those episodes back to back); a long press opens the title. Optional "Fits in an hour" Home row, off by default, turned on in Settings. Checked on the phone emulator November 7 and December 22, including a "2 episodes fit" card played back to back on a second account
3. [x] Guided first-run setup ([TV #88](https://github.com/bagodees/LumaFin-AndroidTV/issues/88)), the TV design the owner approved, adapted to the phone. A fresh install walks through "Step N of 4": find your server (servers on this network fill in, with a plain note and Search again when none answer within 5 seconds), Who's watching? (skipped when the server shows one user or none), sign in (opens on the Quick Connect code, a password one button away, and the password screen straight away when Quick Connect is off) and Make it yours (accent color, autoplay and Wi-Fi-only downloads, Skip first, then a 3-card tour). Connection problems are explained in plain words, judged per address the same way as the TV app. Anyone already signed in sees nothing new; Settings > Setup guide reopens Make it yours. Checked on the phone emulator November 7 with a fresh install; not checked: Who's watching on a server that shows its users, and step 4 straight after a guided sign-in (needs a Quick Connect approval)
4. [x] Choose how library pages open ([TV #114](https://github.com/bagodees/LumaFin-AndroidTV/issues/114)), the sort version the owner approved for the phone: Settings > Libraries open on (A–Z, Recently Added, Newest or Top Rated), per user; the sort chips on a library still change it there. Checked on the emulator December 22
5. [x] Optional theme music ([TV #99](https://github.com/bagodees/LumaFin-AndroidTV/issues/99)), off by default as the owner approved: Settings > Theme music plays a movie's or show's theme song from the server once, quietly, on its page. It stops when the page closes and pauses when the app leaves the screen; it never starts over other audio or while casting, takes no audio focus and reports nothing to the server. Heard on a second account December 22 (The Wire): plays, stops on Back and pauses in the background
6. [x] Switch users and lock them with a PIN ([TV #98](https://github.com/bagodees/LumaFin-AndroidTV/issues/98)), with the minimal user switching the owner approved: several Jellyfin users stay signed in on the device, Settings > Sign-in and users switches, adds or signs out one user, and "Who's watching?" opens when nobody is in use. Each user can set a 4-digit PIN, asked before switching to them, opening the app as them, or opening Sign-in and users; 5 wrong tries wait 30 seconds, and Forgot PIN removes it after the user's Jellyfin password or a Quick Connect approval as that user. The PIN is kept only as a salted hash and left out of backups; it keeps family members apart and isn't strong security. Each user gets fresh screens on a switch. Checked on the emulator December 22 (set, change and remove a PIN, wrong tries and the wait, the PIN on opening the app and in Settings, upgrade from 1.2 keeping the sign-in); also checked with a second signed-in user: switching both ways, the PIN asked only for the locked user, a wrong try, Who's watching listing both, and signing one out; Forgot PIN through a Quick Connect approval removes the PIN (the password way not checked)

## Later

- iPhone, iPad and Apple TV apps will get their own repository.
