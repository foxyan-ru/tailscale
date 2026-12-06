pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

// CI sets MAVEN_CENTRAL_MIRROR because repo.maven.apache.org answers GitHub-hosted runners with
// HTTP 429 (Too Many Requests). Local builds keep using Maven Central directly.
val mavenCentralMirror: String? = providers.environmentVariable("MAVEN_CENTRAL_MIRROR").orNull

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    if (mavenCentralMirror.isNullOrBlank()) {
      mavenCentral()
    } else {
      maven { url = uri(mavenCentralMirror) }
    }
  }
}

rootProject.name = "Tailride"

include(":app")
