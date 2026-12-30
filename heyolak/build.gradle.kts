plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
}

group = "app.heyolak"
version = "0.1.0"

android {
    namespace = "app.heyolak.sdk"
    compileSdk = 36

    defaultConfig {
        // The lowest Google's Play Integrity library supports.
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

kotlin {
    explicitApi()
}

dependencies {
    // `api`: suspend functions are part of what an app calls.
    api(libs.coroutines.core)
    implementation(libs.integrity)

    testImplementation(libs.coroutines.test)
    testImplementation(libs.kotlin.test.junit)
    // Android's own org.json is a stub in unit tests.
    testImplementation(libs.json)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "heyolak-android"
            pom {
                name = "Heyolak for Android"
                url = "https://github.com/heyolak/android-sdk"
                licenses {
                    license {
                        name = "MIT"
                        url = "https://opensource.org/license/mit"
                    }
                }
            }
            afterEvaluate { from(components["release"]) }
        }
    }
}
