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
| 🐉 **Alqanime** | 🇮🇩 Indonesia | Anime & donghua |

> 💡 **Heads up:** Provider availability and playback depend on third-party websites, domains, and video hosts. If a source changes its website, an extension may temporarily stop working until it is updated.

---

## 📥 Installation

### Choose your installation method

| Method | Repository link |
|:--|:--|
| 🔗 **Shortcode** | [tama-stream-uwu](https://cutt.ly/tama-stream-uwu) |
| 🛠️ **Manual** | [repo.json](https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json) |

**1. Shortcode installation**

Use this repository code in CloudStream:

```text
tama-stream-uwu
```

**2. Manual installation**

1. Open **CloudStream**.
2. Go to **Settings → Extensions → Extension repositories**.
3. Select **Add repository**.
4. Paste the [manual repository URL](https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json).
5. Confirm, then open the **Extensions** page and install the extensions you want. Enjoy! 💜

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

This repository contains adapted provider code from other open-source projects. Huge thanks to the original authors for their work!

### ✨ Nonton Indo

- **Upstream:** [ExtremeBoyGG / Nonton Indo](https://github.com/ExtremeBoyGG/nonton-indo)
- **Source revision:** `919b34bcc6df0d7a06186abc21467c7469697c9a` (existing providers)
- **Included providers:** Kuramanime, Kuronime, Otakudesu, Sokuja, Idlix, LK21, MovieBox
- **Original author/copyright notice:** ExtremeBoy / ExtremeBoyGG
- **License:** MIT
- Some provider base URLs and module metadata have been adapted for the domains used by Tama Stream UwU.
- The original MIT notice is preserved in [LICENSES/NONTON-INDO-MIT.txt](LICENSES/NONTON-INDO-MIT.txt).

### 🩵 AnimeX — Alqanime

- **Upstream:** [HatsuneMikuUwU / AnimeX](https://github.com/HatsuneMikuUwU/AnimeX)
- **Source module:** `AlqanimeProvider`
- **Included files:** `Alqanime.kt`, `AlqanimePlugin.kt`, and `AnimeMetadata.kt`
- **License:** GPL-3.0-or-later, as stated by the upstream repository README.
- Alqanime is integrated as its own module without modifying the existing providers.

### ☁️ Other projects

- [CloudStream](https://github.com/recloudstream/cloudstream) — the open-source streaming application and extension platform.

Tama Stream UwU is an independent fork/collection. Provider adaptations, domain updates, and repository maintenance are maintained in this repository. We are not affiliated with the operators of the source websites or the upstream extension projects.

### 📌 License summary

| Provider code | Applicable license |
|:--|:--|
| Nonton Indo-derived providers | MIT |
| Alqanime (AnimeX-derived) | GPL-3.0-or-later |

The applicable license depends on the origin of each extension. Do not assume one license applies to every module. Please review the relevant upstream license and included license notice before redistributing or modifying code.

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
