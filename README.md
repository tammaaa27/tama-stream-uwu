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
| 1 | **Kuronime** | 🇮🇩 ID | 🌸 Anime |
| 2 | **Otakudesu** | 🇮🇩 ID | 🌸 Anime |
| 3 | **Sokuja** | 🇮🇩 ID | 🌸 Anime |
| 4 | **LK21** | 🇮🇩 ID | 🎬 Movies & Series |
| 5 | **MovieBox** | 🌏 International | 🎬 Movies & Series |
| 6 | **Idlix** | 🇮🇩 ID | 🎬 Movies & Series |
| 7 | **Alqanime** | 🇮🇩 ID | 🌸 Anime & 🐉 Donghua |
| 8 | **NontonAnimeID** | 🇮🇩 ID | 🌸 Anime |
| 9 | **Sankanime ID** | 🇮🇩 ID | 🌸 Anime |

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

### Manual Installation

1. Open **CloudStream**.
2. Go to **Settings** → **Extensions** → **Extension repositories** (the menu name may vary by app version).
3. Select **Add repository**.
4. Copy and paste the repository URL below:

   ```text
   https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json
   ```

5. Confirm/add the repository, then open the **Extensions** page.
6. Find the Tama Stream UwU extensions you want and install them.

If the repository does not appear, check that the URL was copied correctly and that your CloudStream app can access the internet.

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

- **Nonton Indo-derived extensions:** MIT License.
- **AnimeX-derived extensions (Alqanime and NontonAnimeID):** GPL-3.0-or-later.

Please read [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and the included license files before redistributing or modifying the extensions. Do not assume that one license applies to every module.

---

## 🙌 Credits

Tama Stream UwU is made possible by the work of the original extension authors and open-source projects:

- ✨ **[ExtremeBoyGG / Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo)** — source of the **Kuronime, Otakudesu, Sokuja, Idlix, LK21,** and **MovieBox** provider implementations.
- 🩵 **[HatsuneMikuUwU / AnimeX](https://github.com/HatsuneMikuUwU/AnimeX)** — source of the **Alqanime** and **NontonAnimeID** provider implementations (GPL-3.0-or-later).
- ☁️ **[CloudStream](https://github.com/recloudstream/cloudstream)** — the open-source streaming application and extension platform.

Provider adaptations, domain updates, and repository maintenance are maintained in [Tama Stream UwU](https://github.com/tammaaa27/tama-stream-uwu).

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for source revisions, attribution details, and license information.

---

<div align="center">

**Thank you for using Tama Stream UwU! 💜**

</div>


<!-- Alqanime provider added; see THIRD_PARTY_NOTICES.md for upstream attribution. -->
