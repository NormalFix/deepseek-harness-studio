plugins {
  id("java")
  id("org.jetbrains.intellij") version "1.17.4"
}

group = "com.dsh.studio"
version = "1.0.0"

repositories {
  mavenCentral()
}

java {
  sourceCompatibility = JavaVersion.VERSION_21
  targetCompatibility = JavaVersion.VERSION_21
}

intellij {
  // The plugin SDK must be a WRITABLE Android Studio installation: the plugin
  // build writes marker files into the SDK directory, and a snap mount is
  // read-only. Point at a real installation or a writable copy of it:
  //
  //   ./gradlew buildPlugin -Pdsh.idePath=/path/to/android-studio
  //
  // The default below is one such writable copy. The target platform is
  // Android Studio 2026.1 (build 261.x): use an installation of that line.
  localPath.set(providers.gradleProperty("dsh.idePath").orElse("/home/tl/android-studio-local"))
  updateSinceUntilBuild.set(false)
  instrumentCode.set(true)
}

tasks {
  patchPluginXml {
    sinceBuild.set("261")
    untilBuild.set("261.*")
  }
  buildPlugin {
    archiveFileName.set("deepseek-harness-studio-${project.version}.zip")
  }
  // Searchable settings index needs a runnable headless IDE; not required
  // for the settings page to work, and the local SDK is snap-based.
  buildSearchableOptions {
    enabled = false
  }
}
