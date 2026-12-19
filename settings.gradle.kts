pluginManagement {
    repositories {
        google()
        // Maven Central through Google's mirror first: repo.maven.apache.org now and then
        // answers 429 to a fresh runner. mavenCentral stays for anything the mirror lacks.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2") }
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2") }
        mavenCentral()
    }
}

rootProject.name = "fl0w"

include(":core", ":app")
