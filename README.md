# HackerTube for TV+

An Android TV app for [HackerTube](https://hackertube.org), the videos that Hacker News recommends. Forked from [ephraimduncan/hackertube.tv](https://github.com/ephraimduncan/hackertube.tv), with TV UI improvements and support for playing videos in either **YouTube** or **SmartTube**.

![The Home screen on a TV](docs/home.png)

## Features

The app has the same pages and the same look as hackertube.org:

- Home, with a chip for each topic area and a sort chip to cycle through feed sorts
- **Fresh HN**, pulling live YouTube submissions directly from Hacker News (`Newest`, `Top (7d)`, and `Top (30d)`) with live HN comments
- Search, by words or by meaning
- Longs, Liked, History and Watch later
- Categories and Playlists
- Player selector at the bottom of the sidebar to switch between **YouTube** and **SmartTube** (persisted across sessions)
- Return to the top of the current section by selecting it again in the sidebar, and focusable page headers so pressing Up brings introductions back into view

To play a video in your chosen player (YouTube or SmartTube), push OK on the video. When the video stops, or when you push Back, the TV shows HackerTube again.

To open the page of a video, hold OK on the video. The page shows the summary, the reason that HN recommends the video, the HN comments, and the next videos. On this page, you can like the video, mark it "Not for me", or save it to Watch later.


## Original HackerTube App:

![The page of a video](docs/details.png)


## HackerTube for Android TV+ App:

![The Fresh HN screen](docs/fresh-hn.jpg)

![The sidebar with Fresh HN and Player toggle](docs/sidebar-fresh-hn.jpg)

## Install on a TV

You must have an Android TV or Google TV with Android 8 or later, and either the YouTube or SmartTube app.

1. On the TV, activate the developer options and network debugging.
2. Download `app-release.apk` from the [latest release](https://github.com/santoshgs/hackertube.tv-plus/releases/latest).
3. Connect to the TV: `adb connect <tv-ip>:5555`.
4. On the TV, accept the debugging prompt.
5. Install the app: `adb install app-release.apk`.

HackerTube then shows in the row of apps on the TV home screen.

## Build

You must have JDK 21 and the Android SDK (platform 37).

```sh
./gradlew assembleRelease
adb install app/build/outputs/apk/release/app-release.apk
```

The release build uses the debug key. Thus, you can install it on your TV without more setup.

## Website

The `site` folder holds the landing page at [hackertube.tv](https://hackertube.tv). The page is HTML and CSS in `site/public`. The page has no build step.

A Cloudflare Worker (`site/worker.js`) sends the files in `site/public`. The Worker also redirects `www.hackertube.tv` and `http://` addresses to `https://hackertube.tv`.

To deploy the site, use this command in the `site` folder:

```sh
bunx wrangler@latest deploy
```

When you release a new version of the app, replace `site/public/hackertube-tv.apk` with the new APK. Then deploy the site again.

## How it works

The app reads the JSON API of hackertube.org. The website uses the same API: `/api/feed`, `/api/list`, `/api/search`, `/api/video`, `/api/related`, `/api/browse`, `/api/playlists` and `/api/playlist`.

For **Fresh HN**, the app queries the public Hacker News Algolia API (`hn.algolia.com/api/v1`) directly for recent YouTube stories and their comment threads, and caches liked/saved/watched Fresh HN videos locally on the device.

The website keeps your likes, history and Watch later list in the browser. The app keeps them on the TV. As on the website, the Home feed sends them to the API, and the API uses them to select your videos.

To play a video, the app sends a YouTube link to the selected player app (YouTube or SmartTube) for TV. We wrote the app in Kotlin with [Compose for TV](https://developer.android.com/training/tv/playback/compose).

## Credits

- Original **HackerTube for TV** app by [Ephraim Duncan](https://github.com/ephraimduncan/hackertube.tv).
- Feed sorting, return-to-top sidebar navigation, and focusable page headers (`feat/ui-tweaks`) by [Adrian Cockburn (@netclectic)](https://github.com/netclectic/hackertube.tv/tree/feat/ui-tweaks).
- The videos, summaries and curation come from [hackertube.org](https://hackertube.org). This project is not part of HackerTube.
- The icons are [Material Symbols](https://github.com/google/material-design-icons) by Google, under the Apache License 2.0.

## License

[MIT](LICENSE)
