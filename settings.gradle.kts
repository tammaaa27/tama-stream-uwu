rootProject.name = "Tama-Stream-UWU"

// Only explicitly reviewed providers are included in builds.
// Add a module here only after its source and dependencies have been audited.
val extensionModules = listOf(
    "Dutamovie21",
    "Idlix",
    "Kuramanime",
    "Kuronime",
    "LK21",
    "MovieBox",
    "Otakudesu",
    "PusatFilm"
)

extensionModules.forEach { module ->
    require(File(rootDir, "$module/build.gradle.kts").exists()) {
        "Missing build.gradle.kts for approved extension module: $module"
    }
    include(module)
}
