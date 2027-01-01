rootProject.name = "Tama-Stream-UWU"

// Automatically include new extension modules added as top-level directories.
val disabled = listOf("Dutamovie21")

File(rootDir, ".").eachDir { dir ->
    if (!disabled.contains(dir.name) && File(dir, "build.gradle.kts").exists()) {
        include(dir.name)
    }
}

fun File.eachDir(block: (File) -> Unit) {
    listFiles()?.filter { it.isDirectory }?.forEach { block(it) }
}

// To include only selected extensions, add their directory names to "disabled"
// or replace the automatic inclusion above with explicit include("ExtensionName") calls.
