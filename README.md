# Tama Stream UwU

A CloudStream extension repository maintained by Tama Kun.

## Project status

This repository is a clean extension scaffold. All provider modules inherited from the original AnimeX fork have been removed. New extensions will be added here later.

## Adding an extension

Create a new top-level directory for each extension (for example, `TamaAnimeProvider/`) and add its `build.gradle.kts` file and source code. The Gradle settings automatically include any top-level directory that contains a `build.gradle.kts` file.

## Building

After adding at least one extension module, run:

```bash
./gradlew make makePluginsJson
```

On Windows:

```powershell
.\gradlew.bat make makePluginsJson
```

GitHub Actions builds the extensions and publishes the generated `.cs3` files and `plugins.json` to the `builds` branch. Builds are skipped while no extension modules exist.

## Add the repository to CloudStream

Repository manifest URL:

```text
https://raw.githubusercontent.com/tammaaa27/tama-stream-uwu/master/repo.json
```

## Origin

Forked from [HatsuneMikuUwU/AnimeX](https://github.com/HatsuneMikuUwU/AnimeX). The upstream provider modules and branding were removed to make room for new extensions.
