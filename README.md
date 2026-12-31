<div align="center">

# 💜 Tama Stream UwU 💜

### Your CloudStream extension hub for anime, donghua, movies & series 🍿

<p>
  <img src="https://img.shields.io/badge/CloudStream-Extensions-8A2BE2?style=for-the-badge&logo=android&logoColor=white" alt="CloudStream Extensions">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android" alt="Android">
  <img src="https://img.shields.io/github/commit-activity/m/tammaaa27/tama-stream-uwu?style=for-the-badge&logo=github&label=Activity" alt="Commit activity">
</p>

**A community-oriented collection of providers for CloudStream.**  
Made with 💜 and a little bit of UwU.

[📥 Install](#-installation) · [🧩 Extensions](#-available-extensions) · [🛠️ Build](#️-build-from-source) · [📜 Credits & licenses](#-credits--third-party-licenses)

</div>

---

## 🧩 Available extensions

| Extension | Region | What you can find |
|:--|:--:|:--|
| 🌸 **Kuramanime** | 🇮🇩 Indonesia | Anime & donghua |
| 🌸 **Kuronime** | 🇮🇩 Indonesia | Anime |
| 🌸 **Otakudesu** | 🇮🇩 Indonesia | Anime |
| 🌸 **Sokuja** | 🇮🇩 Indonesia | Anime |
| 🎬 **LK21** | 🇮🇩 Indonesia | Movies & series |
| 🍿 **MovieBox** | 🌏 International | Movies & series |
| 🎞️ **Idlix** | 🇮🇩 Indonesia | Movies & series |
| 🐉 **NontonAnimeID** | 🇮🇩 Indonesia | Anime |
| 🎬 **Dutamovie21** | 🇮🇩 Indonesia | Movies, TV series & anime |
| 🎬 **Pusat Film** | 🇮🇩 Indonesia | Movies & TV series |
| 🎬 **Rebahin** | 🇮🇩 Indonesia | Movies & TV series (development) |

> 💡 **Heads up:** Provider availability and playback depend on third-party websites, domains, and video hosts. If a source changes its website, an extension may temporarily stop working until it is updated.

---

## 📥 Installation

### Choose your installation method

| Method | Repository |
|:--|:--|
| 🔗 **Manual link** | [Open repo.json](https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json) |
| 🏷️ **Shortcode** | `tama-stream-uwu` |

**1. Manual installation**

Add this repository URL in CloudStream:

```text
https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json
```

**2. Shortcode installation**

Enter this shortcode in CloudStream:

```text
tama-stream-uwu
```

---

## 🛠️ Build from source

Want to build the extensions yourself? Let's go! 🚀

**Requirements**
- JDK 21
- Android SDK

Build all extensions and generate the repository index:

```bash
./gradlew make makePluginsJson
```

**Windows (PowerShell):**

```powershell
.\gradlew.bat make makePluginsJson
```

GitHub Actions builds the `.cs3` packages and publishes them, along with the repository index, to the `builds` branch.

---

## 💜 Credits & third-party licenses

Tama Stream UwU originally started as a fork of [HatsuneMikuUwU / AnimeX](https://github.com/HatsuneMikuUwU/AnimeX). That project is the origin of this repository; the current repository has since been maintained and expanded with additional providers and adaptations. The credits below also document the upstream projects that individual provider code comes from.

### ✨ Nonton Indo

- **Upstream:** [ExtremeBoyGG / Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo)
- **Source revision:** `919b34bcc6df0d7a06186abc21467c7469697c9a` (existing providers)
- **Included providers:** Kuramanime, Kuronime, Otakudesu, Idlix, LK21, MovieBox, Pusat Film
- **Original author/copyright notice:** ExtremeBoy / ExtremeBoyGG
- **License:** MIT
- Some provider base URLs and module metadata have been adapted for the domains used by Tama Stream UwU.
- The original MIT notice is preserved in [LICENSES/NONTON-INDO-MIT.txt](LICENSES/NONTON-INDO-MIT.txt).

### 🐉 NontonAnimeID

- **Upstream source:** [hexated / cloudstream-extensions-hexated](https://github.com/hexated/cloudstream-extensions-hexated)
- The NontonAnimeID provider is adapted from the upstream extension code and maintained in this repository.

### 🎬 Dutamovie21

- **Upstream source:** [Asm0d3usX / CloudX-V2](https://github.com/Asm0d3usX/CloudX-V2)
- The provider implementation is adapted for `https://dutamovie21.stream/` and maintained in this repository.
- **License:** MIT. The upstream copyright and license notice is preserved in [LICENSES/CLOUDX-MIT.txt](LICENSES/CLOUDX-MIT.txt).

### 🎬 Pusat Film

- **Upstream source:** [ExtremeBoyGG / Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo)
- The provider is adapted from its PusatFilm implementation and configured for `https://new3.pusatfilm21info.com/`.
- Original provider author/copyright notice: ExtremeBoyGG.
- The implementation is maintained in this repository.

### 🎬 Rebahin

- **Upstream source:** [ExtremeBoyGG / Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo)
- The provider is adapted from its Rebahin implementation and configured for `http://74.113.235.215/`.
- Original provider author/copyright notice: ExtremeBoyGG.
- The upstream project marks this provider as under development; catalog and playback compatibility should be tested in CloudStream.
- The applicable MIT license notice is preserved in [LICENSES/NONTON-INDO-MIT.txt](LICENSES/NONTON-INDO-MIT.txt).

### ☁️ Other projects

- [CloudStream](https://github.com/recloudstream/cloudstream) — the open-source streaming application and extension platform.

Tama Stream UwU is an independent fork/collection. Provider adaptations, domain updates, and repository maintenance are maintained in this repository. We are not affiliated with the operators of the source websites or the upstream extension projects.

### 📌 License notes

The applicable license depends on the origin of each extension. Please review the relevant upstream license and included license notice before redistributing or modifying provider code.

---

## ⚠️ Disclaimer

- This repository provides CloudStream provider integrations only.
- **This repository does not host, upload, or distribute video or media files.**
- Content is supplied by independent third-party websites and hosts.
- Users are responsible for how they access and use third-party content.
- Please respect copyright laws and the terms applicable in your region.
- For copyright or hosting complaints, contact the relevant website or file host.

---

<div align="center">

### Thanks for checking out Tama Stream UwU! 💜

If you find this project useful, consider giving it a ⭐ on GitHub!

**Happy watching, and enjoy!** 🍿✨

</div>

