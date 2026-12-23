<h1 align="center">LumaFin for Android</h1>
<h3 align="center">A <a href="https://jellyfin.org">Jellyfin</a> client for Android phones, foldables and tablets</h3>

<p align="center"><strong>Download and install: <a href="https://getlumafin.com">getlumafin.com</a></strong></p>

LumaFin for Android brings the LumaFin experience to touch screens. Every screen follows the size of the
window, so it works on phones, folded and unfolded foldables, and tablets in either orientation.

- Home with Continue Watching, Next Up and recently added titles, plus optional Seerr rows
- Libraries sorted by name, date added, release or rating, with title pages, cast pages and search
- Playback with audio and subtitle choices, picture-in-picture, and a tabletop layout on half-open foldables
- Downloads for offline viewing, and Play on for Chromecast or another Jellyfin app on your account

You need a Jellyfin server and an account on it. Seerr rows and requests also need the SeerrFin plugin on that server.

## Releases

- **1.2.0** is the current release. Get it from [getlumafin.com](https://getlumafin.com) or the
  [latest release](https://github.com/bagodees/LumaFin-Android/releases/latest).
- **Test builds** of the next version are the pre-releases on the
  [releases page](https://github.com/bagodees/LumaFin-Android/releases). They send crash reports to LumaFin's own crash
  server, with server addresses and sign-in tokens removed. Full releases don't.

It runs on Android 6 and newer. The [roadmap](ROADMAP.md) has what's coming and how to report a problem.

## Coming in 1.3

- **Fits tonight:** say how much time you have and see what fits, including two episodes back to back
- **Accent colors:** cyan, violet, mint, amber or rose, for each user
- **More than one user** on a device, with "Who's watching?" and an optional PIN for each
- **Guided setup** for new installs, with a short tour
- **Theme music** on movie and show pages, if your server has it (off by default)
- **Libraries open on** the sort you choose
- A faster Home, and a player that keeps its place

## Screenshots

These show the 1.3 test version.

| Home | Fits tonight | Accent colors |
| --- | --- | --- |
| <img alt="Phone Home with a Fits tonight button, the Continue Watching, Next Up and Recently Added Movies rows, and tabs along the bottom" src="docs/screenshots/play/phone/1-home.jpg" /> | <img alt="Fits tonight with 1 hour selected, listing titles to finish and a next episode, each with the time it would end" src="docs/screenshots/play/phone/2-fits-tonight.jpg" /> | <img alt="Make it yours page in violet, with five accent colors and switches for the next episode and Wi-Fi only downloads" src="docs/screenshots/play/phone/8-accent-colors.jpg" /> |

| Movie | Show | Downloads |
| --- | --- | --- |
| <img alt="Charge movie page with Resume, Play on, Downloaded and Mark watched buttons, the description and a More Like This row" src="docs/screenshots/play/phone/3-movie.jpg" /> | <img alt="Pioneer One show page with Play S1 E5, Play on and Mark watched buttons, a Season 1 chip, Download season and the first episodes" src="docs/screenshots/play/phone/4-show.jpg" /> | <img alt="Downloads page with three downloaded films, their sizes and how much of each has been watched" src="docs/screenshots/play/phone/6-downloads.jpg" /> |

**Player**

<img alt="Player in landscape showing Sprite Fright, with back, pause and forward buttons, a seek bar, subtitles and settings" src="docs/screenshots/play/phone/5-player.jpg" />

**Tablet**

<img alt="Tablet Home with a side menu, a large Sprite Fright preview, the Fits tonight button and the Continue Watching row" src="docs/screenshots/play/tablet-10/1-home.jpg" />

**Unfolded foldable**

<img alt="Pioneer One on an unfolded foldable, with the show details on the left and six episodes on the right" src="docs/screenshots/play/foldable/2-show.jpg" />

<sub>Screenshots show Creative Commons films from Blender Studio ([studio.blender.org](https://studio.blender.org/films/)),
CC BY, and Pioneer One by Josh Bernhard and Bracey Smith, Creative Commons.</sub>

The TV app (Android TV, Google TV and Fire TV) is
[LumaFin-AndroidTV](https://github.com/bagodees/LumaFin-AndroidTV).

This is not an officially supported Jellyfin project. See [LICENSE](LICENSE) for license details.
