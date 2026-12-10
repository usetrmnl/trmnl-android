<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="project-resources/gh-banner/readme-banner-dark.png" />
    <source media="(prefers-color-scheme: light)" srcset="project-resources/gh-banner/readme-banner-light.png" />
    <img src="project-resources/gh-banner/readme-banner-light.png" alt="TRMNL Display — Turn any Android phone, tablet, or ePaper device into a quiet TRMNL display" width="100%" />
  </picture>
</p>

[![Android CI](https://github.com/usetrmnl/trmnl-android/actions/workflows/android.yml/badge.svg)](https://github.com/usetrmnl/trmnl-android/actions/workflows/android.yml) [![Android Release Build](https://github.com/usetrmnl/trmnl-android/actions/workflows/android-release.yml/badge.svg)](https://github.com/usetrmnl/trmnl-android/actions/workflows/android-release.yml) [![latest-build](https://badgen.net/github/release/usetrmnl/trmnl-android?label=Latest%20Build)](https://github.com/usetrmnl/trmnl-android/releases/latest) [![](https://playbadges.pavi2410.com/badge/downloads?id=ink.trmnl.android&pretty)](https://play.google.com/store/apps/details?id=ink.trmnl.android&pcampaignid=web_share)

# Android - TRMNL
A simple app to show TRMNL's content to your Android devices like Phone, Tablet, e-Ink Display.

## Application Overview

The TRMNL app serves as a digital display for TRMNL e-ink devices and BYOS installations. The app connects to the TRMNL or BYOS API server, fetches display data, and shows it on Android devices. It can function both as a mirror for existing TRMNL devices or as a standalone TRMNL device connected directly to BYOS or TRMNL (with BYOD add-on) servers.

### Key Features

- [x] Token-based authentication with the TRMNL/BYOS API
- [x] Automatic periodic image refresh from the server
- [x] Adaptive refresh rate based on server response config
- [x] Manual refresh capabilities and option to load next playlist image
- [x] Support for custom server URLs for your BYOS installations
- [x] Refresh history logging for tracking & validation

## 📜 Requirements/Preconditions
You must have a **valid** `access-token` or `ID` _(MAC Address)_ to access the [screen content](https://docs.trmnl.com/go/private-api/fetch-screen-content) using TRMNL server API.

Here are some of the known ways you can get access to the `access-token`.

1. You must own a [TRMNL](https://trmnl.com/) device with "developer edition" add-on purchased
2. You have purchased their [BYOD](https://docs.trmnl.com/go/diy/byod-s) product.
3. You have self-serve installation of TRMNL service using [BYOS](https://docs.trmnl.com/go/diy/byos)
4. Your Android device OS version is `9.0` or higher (_for older devices try [trmnl-android-legacy-lite](https://github.com/layuso/trmnl-android-legacy-lite)_)


### 📱 Google Play Store
Download the app from Google Play Store:

<a href="https://play.google.com/store/apps/details?id=ink.trmnl.android" target="_blank"><img src="https://liquidlabs.ca/img/google-play.svg" height="45"></a>


### Setup
1. Configure the API `access-token` or `ID` _(MAC Address)_ in the app settings
2. Save the token and keep the app always-on with the TRMNL's display image showing.

<img alt="Demo Video" src="project-resources/video-demo/v2.13.0/2026-08-16%2009.02.58.gif" width="500">  

### Limitations 🚧
1. Right now, screen lock using Google's [recommended](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on) **`FLAG_KEEP_SCREEN_ON`** may **not** work on some on e-Ink tablet due to strict battery optimization. So, if you plan to keep the screen on indefinitely, you should set that in the device settings.
    * On normal Android tablet or device, screen wake lock should ideally work. However it's not recommended to use it without device being always plugged-in 🔌.
2. **Background refresh minimum (`15 min`)**: When the app is in the background or the screen is off, the app relies on Android `WorkManager` to conserve battery. `WorkManager` enforces an OS-level minimum of ⏰ `15 min` for periodic work (plus a `60 s` buffer before enqueuing).
    * **While the display screen is active on screen**, sub-15-minute refresh intervals (such as TRMNL+ `5 min` or custom BYOS `1–5 min`) refresh at the exact server-configured interval via a lifecycle-scoped foreground ticker, and automatically catch up on resume if the cached image is stale.
    * When the app is backgrounded or the screen turns off, the foreground ticker pauses automatically and `WorkManager` handles background refreshes at the 15-minute floor to preserve battery life.
3. App has minimum version requirement of **`9.0`**, see [discussion](https://github.com/usetrmnl/trmnl-android/issues/101#issuecomment-4182812396) for more info.



## <img src="project-resources/logo/android-logo-head.svg" width="60" alt="android logo"/>Android Development & Contribution Guide
See [CONTRIBUTING.md](CONTRIBUTING.md) for more details on how to get started and contribute to the project.

---

## Related References 📖
* https://trmnl.com/
* https://trmnl.com/integrations
* https://github.com/usetrmnl/


### Related App - TRMNL Buddy
<img width="96" height="96" alt="App Icon" src="https://github.com/user-attachments/assets/f5871ce0-786d-4f2f-aa51-1c6b72413bf7" align="right" />

Your companion app to monitor and manage your TRMNL e-ink displays on the go.

**TRMNL Android Buddy** is the essential companion app for managing your [TRMNL](https://trmnl.com) e-ink display devices. Monitor device health, track battery life over time, and stay on top of your displays' status—all from your Android phone.

<a href="https://play.google.com/store/apps/details?id=ink.trmnl.android.buddy&pcampaignid=web_share" target="_blank"><img src="https://liquidlabs.ca/img/google-play.svg" height="45"></a>
