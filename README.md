<div align="center">

<img src="assets/logo.svg" alt="WG Tunnel logo" width="96" height="96" />

# WG Tunnel Android

**An advanced, open-source client for [WireGuard](https://www.wireguard.com/) and [AmneziaWG](https://docs.amnezia.org/documentation/amnezia-wg/) on Android.**

Auto-tunneling, multihop, a tunnel-independent kill switch, encrypted and split DNS, local proxying, and AmneziaWG obfuscation.

[![Zapstore](https://img.shields.io/badge/Zapstore-555?style=for-the-badge&logo=data%3Aimage%2Fsvg%2Bxml%3Bbase64%2CPHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIxOSIgaGVpZ2h0PSIzMiIgdmlld0JveD0iMCAwIDE5IDMyIj48cGF0aCBmaWxsPSIjZmZmIiBkPSJNMTguODM3OSAxMy45NzExTDguODQ5NTYgMC4zNTYwODZDOC4zMDQ2NCAtMC4zODY2ODQgNy4xMDQzOCAwLjEyODQ3OSA3LjMwMTAzIDEuMDIwNzNMOS4wNDY4NiA4Ljk0MjMyQzkuMTYyNjggOS40Njc4MyA4Ljc0ODg3IDkuOTYyNjYgOC4xOTY0MSA5Ljk1OTNMMC44NzEwMzIgOS45MTQ3N0MwLjE5NDkzNCA5LjkxMDY2IC0wLjIyMzk3NSAxMC42MjkzIDAuMTI2NzQ4IDExLjE5MTZMNy42OTc0MyAyMy4zMjk3QzcuOTk5NTcgMjMuODE0MSA3LjczMjY0IDI0LjQ0NDcgNy4xNjc0NCAyNC41ODE2TDUuNDA5NTggMjUuMDA3NkM0LjcwMTk5IDI1LjE3OSA0LjUxNzI3IDI2LjA3MzQgNS4xMDE4NiAyNi40OTc0TDEyLjQ1NzIgMzEuODMyNkMxMi45NTU0IDMyLjE5NCAxMy42NzExIDMxLjk0MTEgMTMuODE0NyAzMS4zNTI5TDE1Ljg1MDUgMjMuMDE1MkMxNi4wMTM3IDIyLjM0NjUgMTUuMzI4MSAyMS43ODAxIDE0LjY3NjIgMjIuMDQ1MkwxMy4wNjYxIDIyLjcwMDFDMTIuNTYxOSAyMi45MDUyIDExLjk5MSAyMi42MDkyIDExLjg4NDkgMjIuMDg3N0wxMC43NTIxIDE2LjUyMjRDMTAuNjQ4NiAxNi4wMTQgMTEuMDM4IDE1LjUzNjUgMTEuNTcwNCAxNS41MTg4TDE4LjE2MzkgMTUuMjk5OEMxOC44NTI5IDE1LjI3NjkgMTkuMjM4MyAxNC41MTcgMTguODM3OSAxMy45NzExWiIvPjwvc3ZnPg%3D%3D&logoColor=white)](https://zapstore.dev/apps/com.zaneschepke.wireguardautotunnel)
[![Google Play](https://img.shields.io/badge/Google_Play-555?style=for-the-badge&logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=com.zaneschepke.wireguardautotunnel)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-555?style=for-the-badge&logo=fdroid&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/com.zaneschepke.wireguardautotunnel)
[![WG Tunnel F-Droid](https://img.shields.io/badge/WGT_F--Droid-555?style=for-the-badge&logo=fdroid&logoColor=white)](https://fdroid.wgtunnel.com)
[![Obtainium](https://img.shields.io/badge/Obtainium-555?style=for-the-badge&logo=obtainium&logoColor=white)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.zaneschepke.wireguardautotunnel%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fzaneschepke%2Fwgtunnel%22%2C%22author%22%3A%22zaneschepke%22%2C%22name%22%3A%22WG%20Tunnel%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22filterReleaseNotesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22verifyLatestTag%5C%22%3Atrue%2C%5C%22sortMethodChoice%5C%22%3A%5C%22date%5C%22%2C%5C%22useLatestAssetDateAsReleaseDate%5C%22%3Afalse%2C%5C%22releaseTitleAsVersion%5C%22%3Afalse%2C%5C%22trackOnly%5C%22%3Afalse%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%22%5C%22%2C%5C%22versionDetection%5C%22%3Atrue%2C%5C%22releaseDateAsVersion%5C%22%3Afalse%2C%5C%22useVersionCodeAsOSVersion%5C%22%3Afalse%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22invertAPKFilter%5C%22%3Afalse%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%2C%5C%22appName%5C%22%3A%5C%22WG%20Tunnel%5C%22%2C%5C%22appAuthor%5C%22%3A%5C%22Zane%20Schepke%5C%22%2C%5C%22shizukuPretendToBeGooglePlay%5C%22%3Afalse%2C%5C%22allowInsecure%5C%22%3Afalse%2C%5C%22exemptFromBackgroundUpdates%5C%22%3Afalse%2C%5C%22skipUpdateNotifications%5C%22%3Afalse%2C%5C%22about%5C%22%3A%5C%22%5C%22%2C%5C%22refreshBeforeDownload%5C%22%3Afalse%7D%22%2C%22overrideSource%22%3Anull%7D)
[![GitHub](https://img.shields.io/badge/GitHub-555?style=for-the-badge&logo=github&logoColor=white)](https://github.com/wgtunnel/android/releases/latest)

[![Latest release](https://img.shields.io/github/v/release/wgtunnel/android?label=release&style=for-the-badge&labelColor=555&color=79C0FF)](https://github.com/wgtunnel/android/releases/latest)
[![Reproducible build](https://shields.rbtlog.dev/simple/com.zaneschepke.wireguardautotunnel?style=for-the-badge)](https://shields.rbtlog.dev/com.zaneschepke.wireguardautotunnel)
[![License](https://img.shields.io/github/license/wgtunnel/android?style=for-the-badge&labelColor=555&color=F2C94C)](LICENSE)

[Website](https://wgtunnel.com) · [Docs](https://wgtunnel.com/docs/getting-started/) · [Telegram](https://t.me/wgtunnel) · [Matrix](https://matrix.to/#/#wg-tunnel-space:matrix.org) · [Sponsor](https://github.com/sponsors/zaneschepke)

<!-- TOP-SPONSORS-START -->
**Sponsored by**

<a href="https://getblancvpn.com"><img src="https://raw.githubusercontent.com/wgtunnel/sponsors/master/output/top/blancvpn.svg" alt="BlancVPN" height="64" /></a>
<!-- TOP-SPONSORS-END -->

</div>

## Screenshots

<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_tunnels.png" width="200" alt="Tunnels">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_tunnel_settings.png" width="200" alt="Tunnel settings">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6_settings.png" width="200" alt="Settings">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_auto_tunnel.png" width="200" alt="Auto-tunnel">
</p>

## Features

- **Auto-tunneling:** Turn tunnels on, off, or switch them based on network conditions, and fall back to another tunnel when a server is unreachable.
- **Kill switch:** Block all traffic outside the tunnel, even when no tunnel is running.
- **AmneziaWG obfuscation:** Resist DPI-based blocking, with obfuscation that works on AmneziaWG and standard WireGuard servers.
- **Multihop:** Send a tunnel through another tunnel, on your device.
- **Encrypted and split DNS:** Use DoH or DoT for DNS and for looking up your server, split DNS by domain, and control stray DNS requests.
- **Reliable connections:** Traffic is protected from the moment a tunnel starts. Tunnels recover from network changes, server address changes, and IPv6 failures without dropping protection.
- **Split tunneling:** Choose which apps use the tunnel.
- **Local proxy:** Use a tunnel as a local SOCKS5 or HTTP proxy, to run it alongside another VPN or share it with other devices.

Also includes a widget, Quick Settings tiles, app shortcuts, Tasker and MacroDroid automation, app lock, Android TV support, and more.

**[See the full feature list on the website →](https://wgtunnel.com/docs/features)**

WG Tunnel doesn't include any VPN servers. You'll need a WireGuard or AmneziaWG config from your VPN provider or your own server. See [Getting Started](https://wgtunnel.com/docs/getting-started) to set up your first tunnel.

## Development

### App build

```sh
git clone https://github.com/wgtunnel/android
cd android
./gradlew assembleDebug
```

### Full build (app + core)

To build against a local core (native JNI, backend, parser, hevtunnel), clone **core next to this repo**:

```
parent/
  android/    # this repository
  core/       # https://github.com/wgtunnel/core
```

```sh
cd /path/to/parent
git clone https://github.com/wgtunnel/android
git clone --recurse-submodules https://github.com/wgtunnel/core
cd android
```

You also need the [core build requirements](https://github.com/wgtunnel/core#requirements) (JDK 21, Android SDK and NDK, `make`, a C toolchain).

Then switch Gradle from Maven Central to the composite build:

1. In `settings.gradle.kts`, uncomment the local-dev `includeBuild`:

```kotlin
// Local dev
includeBuild("../core") {
	dependencySubstitution {
		substitute(module("com.wgtunnel:backend"))
			.using(project(":backend"))
		substitute(module("com.wgtunnel:backend-android"))
			.using(project(":backend"))
		substitute(module("com.wgtunnel:backend-android-jni"))
			.using(project(":backend-android-jni"))
		substitute(module("com.wgtunnel:hevtunnel"))
			.using(project(":hevtunnel"))
		substitute(module("com.wgtunnel:parser"))
			.using(project(":parser"))
	}
}
```

2. Build from `android/`:

```sh
./gradlew assembleDebug
```

Please restore the commented `includeBuild` before opening a PR.

## Sponsors

WG Tunnel would not be possible without the sponsors that keep it going. Thank you so much to everyone below, and to everyone who supports the project privately. ❤️

If WG Tunnel is useful to you, please consider [sponsoring the project](https://github.com/sponsors/zaneschepke).

<!-- SPONSORS-START -->
<p align="center">
  <b>Top Sponsors</b>
  <br />
  <br />
  <a href="https://getblancvpn.com"><img src="https://raw.githubusercontent.com/wgtunnel/sponsors/master/output/top/blancvpn.svg" alt="BlancVPN" height="64" /></a>
</p>

<p align="center">
  <b>Backers</b>
  <br />
  <br />
  <a href="https://liberapay.com/~1937554"><img src="https://seccdn.libravatar.org/avatar/794c23cf2741c7fe1d952b1c8698f8d4?s=160&amp;d=404&amp;=1" alt="Liberapay patron" title="Liberapay patron" width="40" height="40" /></a>
</p>
<!-- SPONSORS-END -->

## Translation

Help translate WG Tunnel on [Crowdin](https://translate.wgtunnel.com/project/wgtunnel/invite?h=11b5b7bf2099293095775d4477320c772818907).

<!-- CROWDIN-CONTRIBUTORS-START -->
<table>
  <tbody>
    <tr>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/zaneschepke"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/16294570/medium/965e75d46c8e69124d9ad93b6648d70a.jpg" />
          <br />
          <sub><b>Zane Schepke</b></sub>
          <br />
          <sub><b>(zaneschepke)</b></sub></a>
        <br />
        <sub><b>249913 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Pida88"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17799913/medium/ac2cec66927300857724bef7bd432cd3.jpg" />
          <br />
          <sub><b>Pida</b></sub>
          <br />
          <sub><b>(Pida88)</b></sub></a>
        <br />
        <sub><b>6631 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/martinellimarco"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17936585/medium/3e4a64d969fa19dca9cda5134eb75ace.png" />
          <br />
          <sub><b>Marco Martinelli</b></sub>
          <br />
          <sub><b>(martinellimarco)</b></sub></a>
        <br />
        <sub><b>5639 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/gustvroch"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/18012629/medium/3d1956df7495a5738f711d82b2e4f374.jpeg" />
          <br />
          <sub><b>Gustavo Rocha</b></sub>
          <br />
          <sub><b>(gustvroch)</b></sub></a>
        <br />
        <sub><b>5564 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Matthaiks"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/13139078/medium/27126ff13e6785d239e4cf1d47016adc.png" />
          <br />
          <sub><b>Matthaiks</b></sub></a>
        <br />
        <sub><b>3021 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/sosboy-san"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/18007463/medium/097318a3b23c3de1eb32ef09893be3a5.png" />
          <br />
          <sub><b>HIDE</b></sub>
          <br />
          <sub><b>(sosboy-san)</b></sub></a>
        <br />
        <sub><b>2168 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Surfoo"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/12385147/medium/2d69c468ab233ce1d371a4323309190e_default.png" />
          <br />
          <sub><b>Surfoo</b></sub></a>
        <br />
        <sub><b>1984 words</b></sub>
      </td>
    </tr>
    <tr>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/powerscre"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17488210/medium/5a2cf9ea54846c897f7cd081d6406225_default.png" />
          <br />
          <sub><b>powerscre</b></sub></a>
        <br />
        <sub><b>1653 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/cyanwolfg"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/15465504/medium/c294e2b66970ece817e0639c12319b48.png" />
          <br />
          <sub><b>CyanWolf</b></sub>
          <br />
          <sub><b>(cyanwolfg)</b></sub></a>
        <br />
        <sub><b>1306 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/solokot"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/12939368/medium/23417b511371f5884018368baa1de8f3.jpg" />
          <br />
          <sub><b>solokot</b></sub></a>
        <br />
        <sub><b>1254 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/EvanTechDev"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17786633/medium/75db2d8a253d39f149683c270378d8c0.jpeg" />
          <br />
          <sub><b>Evan Huang</b></sub>
          <br />
          <sub><b>(EvanTechDev)</b></sub></a>
        <br />
        <sub><b>1136 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Kachelkaiser"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/14763406/medium/41a6a5b4c31c125385ed16dc64bcdc3e.jpg" />
          <br />
          <sub><b>Kachelkaiser</b></sub></a>
        <br />
        <sub><b>1058 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/alis36"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17816977/medium/be84bd9763853d31c10c09f3708fb72b.jpeg" />
          <br />
          <sub><b>Ali Saeedi</b></sub>
          <br />
          <sub><b>(alis36)</b></sub></a>
        <br />
        <sub><b>1050 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/justcontributor"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/13442389/medium/a6e71d4e535abf3b6d5c954658a93c70.jpg" />
          <br />
          <sub><b>그냥기여자</b></sub>
          <br />
          <sub><b>(justcontributor)</b></sub></a>
        <br />
        <sub><b>965 words</b></sub>
      </td>
    </tr>
    <tr>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/LEDPixel"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17784119/medium/fb3350aedffaf9c73b3f9de283b92b3e_default.png" />
          <br />
          <sub><b>LEDPixel</b></sub></a>
        <br />
        <sub><b>950 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/ppac"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/14481388/medium/a640e3856ebc6794ff424b663627bf6f.png" />
          <br />
          <sub><b>Philip</b></sub>
          <br />
          <sub><b>(ppac)</b></sub></a>
        <br />
        <sub><b>682 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Vladimir15426"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/13545542/medium/93cab74a19ac4bb535527f31f2d1199b_default.png" />
          <br />
          <sub><b>Vladimir</b></sub>
          <br />
          <sub><b>(Vladimir15426)</b></sub></a>
        <br />
        <sub><b>537 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/tehb29"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17950253/medium/73287160ada318e24dae684912e5f3d5.png" />
          <br />
          <sub><b>Den</b></sub>
          <br />
          <sub><b>(tehb29)</b></sub></a>
        <br />
        <sub><b>460 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/pixnet"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17785035/medium/ba0625fb3822f186f2a2892f443d5af9_default.png" />
          <br />
          <sub><b>pixnet</b></sub></a>
        <br />
        <sub><b>378 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/zlronron159"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/13014680/medium/54f9e03c69b4f779ba7ef0f6e2ea70c7.jpg" />
          <br />
          <sub><b>ron</b></sub>
          <br />
          <sub><b>(zlronron159)</b></sub></a>
        <br />
        <sub><b>320 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/YuryKomar"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17782179/medium/687a5b3ebd16654bef045ab89c24d237_default.png" />
          <br />
          <sub><b>YuryKomar</b></sub></a>
        <br />
        <sub><b>271 words</b></sub>
      </td>
    </tr>
    <tr>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/TrainsLater"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17735369/medium/fb369833f9b67141e2823873bfbacde2_default.png" />
          <br />
          <sub><b>TrainsLater</b></sub></a>
        <br />
        <sub><b>265 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/georgybog"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/14779108/medium/da357a1603284460ec743f3c8cb51ba5.png" />
          <br />
          <sub><b>georgybog</b></sub></a>
        <br />
        <sub><b>257 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/ufukart"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/12724106/medium/158aab39c13c4ee751d500c8fdc7b751.png" />
          <br />
          <sub><b>Ufuk Baser</b></sub>
          <br />
          <sub><b>(ufukart)</b></sub></a>
        <br />
        <sub><b>187 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/noname000"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/18006399/medium/d6ef0eced0af368dcb3ce35e3a07b696_default.png" />
          <br />
          <sub><b>noname000</b></sub></a>
        <br />
        <sub><b>131 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/henrik.sozzi"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/15960015/medium/65ba1d3c4d09ecc21c35ab238cb21321.jpeg" />
          <br />
          <sub><b>Henrik Sozzi</b></sub>
          <br />
          <sub><b>(henrik.sozzi)</b></sub></a>
        <br />
        <sub><b>130 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/darbrzozo"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17844297/medium/80791831ba4d2a563c6044832cd1a9e7.png" />
          <br />
          <sub><b>Dariusz</b></sub>
          <br />
          <sub><b>(darbrzozo)</b></sub></a>
        <br />
        <sub><b>125 words</b></sub>
      </td>
      <td align="center" valign="top">
        <a href="https://crowdin.com/profile/Dreamblaze"><img alt="logo" width="32" src="https://crowdin-static.cf-downloads.crowdin.com/avatar/17198590/medium/62c620a5b2c33ff8e261bfa583e43089_default.png" />
          <br />
          <sub><b>Dreamblaze</b></sub></a>
        <br />
        <sub><b>115 words</b></sub>
      </td>
    </tr>
  </tbody>
</table><a href="https://translate.wgtunnel.com/project/wgtunnel/invite?h=11b5b7bf2099293095775d4477320c772818907" target="_blank">Translate in Crowdin 🚀</a>
<!-- CROWDIN-CONTRIBUTORS-END -->

## Acknowledgements

Thank you to the following:

- All of the users that have helped contribute to the project with ideas, translations, feedback, bug reports, testing, and donations.
- [WireGuard](https://www.wireguard.com/) - Jason A. Donenfeld (https://github.com/WireGuard/wireguard-android)
- [AmneziaWG](https://docs.amnezia.org/documentation/amnezia-wg/) - Amnezia Team (https://github.com/amnezia-vpn/amneziawg-android)
- [JetBrains](https://jetbrains.com) - For supporting open-source developers with free software licenses.

WG Tunnel is an independent project and isn't affiliated with WireGuard or Amnezia. "WireGuard" is a registered trademark of Jason A. Donenfeld.

## Trademarks

"WG Tunnel" and the WG Tunnel logo are trademarks of Zane Schepke and aren't covered by
the MIT License. Forks must use their own name, icon and app id. See [TRADEMARKS.md](TRADEMARKS.md).

## Contributing

Any contributions in the form of feedback, issues, code, or translations are welcome and much
appreciated!

For PRs, please make sure to format before submitting.

```sh
./gradlew format
```

CI runs `./gradlew formatCheck`, which uses the same files and style as `format`. If that job fails, run `./gradlew format` and commit the result.

If your PR requires [core](https://github.com/wgtunnel/core) changes, please link the associated PR. 
