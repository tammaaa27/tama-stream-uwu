<div align="center">

# 💜 Tama Stream UwU 💜

**A collection of CloudStream extensions for Indonesian anime, donghua, movies, and series. 🇮🇩**

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com)
[![License](https://img.shields.io/badge/License-Mixed%20%2F%20See%20Notices-blue?style=for-the-badge&logo=opensourceinitiative&logoColor=white)](https://github.com/tammaaa27/tama-stream-uwu/blob/master/THIRD_PARTY_NOTICES.md)
[![Commits](https://img.shields.io/github/commit-activity/m/tammaaa27/tama-stream-uwu?style=for-the-badge&logo=github)](https://github.com/tammaaa27/tama-stream-uwu/commits/master)
[![GitHub](https://img.shields.io/badge/GitHub-Repository-181717?style=for-the-badge&logo=github)](https://github.com/tammaaa27/tama-stream-uwu)

</div>

---

## 📦 Available Extensions

| No. | Extension | Region | Content Type |
| :--- | :--- | :--- | :--- |
| 1 | **Alqanime** | 🇮🇩 ID | 🌸 Anime & 🐉 Donghua |
| 2 | **Kuronime** | 🇮🇩 ID | 🌸 Anime |
| 3 | **Otakudesu** | 🇮🇩 ID | 🌸 Anime |
| 4 | **Sokuja** | 🇮🇩 ID | 🌸 Anime |
| 5 | **NontonAnimeID** | 🇮🇩 ID | 🌸 Anime |
| 6 | **LK21** | 🇮🇩 ID | 🎬 Movies & Series |
| 7 | **MovieBox** | 🌏 International | 🎬 Movies & Series |
| 8 | **Idlix** | 🇮🇩 ID | 🎬 Movies & Series |

> [!NOTE]
> Extension availability and playback depend on the source websites, their domains, and third-party video hosts. Website changes may temporarily break a provider.

> [!WARNING]
> **Disclaimer & Legal Notice**
>
> These extensions work as content-source integrations for CloudStream. This repository does not host, upload, or distribute video or media files.
> - Content is provided by independent third-party websites and hosts.
> - Users are responsible for how they access and use third-party content.
> - Please respect copyright laws and the terms applicable in your region.
> - For copyright or hosting complaints, contact the relevant website or file host.

---

## 🚀 How to Install

### Option 1: 1-Click Install (Mobile)

Open this page on an Android device with **CloudStream** installed, then tap the button below to add Tama Stream UwU automatically.

<div align="center">

<a href="cloudstreamrepo://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json">
  <img src="https://img.shields.io/badge/⚡_Install_Repository-CloudStream-005FFF?style=for-the-badge&logo=android&logoColor=white" alt="Install Tama Stream UwU in CloudStream">
</a>

</div>

If the button does not open CloudStream, make sure the app is installed and try opening this page in your Android browser.

---

## 🛠️ Build

**Requirements:** JDK 21 and Android SDK.

Build all extensions and generate the repository index:

```bash
./gradlew make makePluginsJson
```

On Windows:

```powershell
.\gradlew.bat make makePluginsJson
```

GitHub Actions builds the `.cs3` extension packages and publishes them, together with the repository index, to the `builds` branch.

---

## 📜 License

This repository contains code from multiple upstream projects with different licenses. The applicable license depends on the origin of each extension.

- **AnimeX-derived extensions:** GNU General Public License v3 or later.
- **Nonton Indo-derived extensions:** MIT License.

Please read [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and the included license files before redistributing or modifying the extensions. Do not assume that one license applies to every module.

---

## 🙌 Credits

Tama Stream UwU is made possible by the work of the original extension authors and open-source projects:

- 🩵 **[HatsuneMikuUwU / AnimeX](https://github.com/HatsuneMikuUwU/AnimeX)** — source of the **Alqanime** and **NontonAnimeID** provider implementations.
- ✨ **[ExtremeBoyGG / Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo)** — source of the **Kuronime, Otakudesu, Sokuja, Idlix, LK21,** and **MovieBox** provider implementations.
- ☁️ **[CloudStream](https://github.com/recloudstream/cloudstream)** — the open-source streaming application and extension platform.

Provider adaptations, domain updates, and repository maintenance are maintained in [Tama Stream UwU](https://github.com/tammaaa27/tama-stream-uwu).

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for source revisions, attribution details, and license information.

---

<div align="center">

**Thank you for using Tama Stream UwU! 💜**

</div>
