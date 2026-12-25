# Tama Stream UwU

CloudStream extensions for Indonesian anime, movies, and series.

## Extensions

| Extension | Source website | Content | Build status |
|---|---|---|---|
| Alqanime | https://alqanime.net | Anime / donghua | Upstream status |
| Kuronime | https://kuronime.sbs | Anime | Beta |
| Otakudesu | https://otakudesu.show | Anime | Beta (domain adapted) |
| Sokuja | https://x6.sokuja.uk | Anime | Upstream status |
| NontonAnimeID | https://s13.nontonanimeid.boats | Anime | Beta |
| LK21 | https://tv13.lk21official.cc | Movies / series | Beta (host redirects to tv14) |
| MovieBox | https://moviebox01.com | Movies / series | Beta (domain adapted) |
| Idlix | https://z4.idlixku.com | Movies / series | Beta (domain adapted) |

The provider modules are included as separate Gradle projects. Each module is automatically included when its top-level directory contains a `build.gradle.kts` file.

## Build

Requirements: JDK 21 and Android SDK.

Build all extensions and the repository index:

```bash
./gradlew make makePluginsJson
```

On Windows:

```powershell
.\gradlew.bat make makePluginsJson
```

GitHub Actions builds the `.cs3` packages and publishes them, along with `plugins.json`, to the `builds` branch.

The initial build is pending CI validation; the imported providers have not yet been compiled and tested together in this repository.

## Install in CloudStream

Add this repository manifest URL:

```text
https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json
```

## Notes

- Provider compatibility depends on the upstream websites, their domains, page structure, and third-party video hosts.
- LK21 currently redirects the supplied `tv13` hostname to `tv14.lk21official.cc`.
- Some domains were changed from the upstream implementations to the hostnames listed above. Those providers are marked Beta until they have been built and tested end-to-end.
- This repository does not host media. Only access content you are legally entitled to view, and follow the applicable laws and website terms.

## Credits and licensing

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for provider origins, author attribution, and per-source licensing.
