package za.co.hbit.codedeck.about

import za.co.hbit.about.AboutApp
import za.co.hbit.about.LicenceGroup
import za.co.hbit.about.LicenceLink
import za.co.hbit.about.Library
import za.co.hbit.about.Release
import za.co.hbit.codedeck.R

/**
 * CodeDeck's part of the shared About page. The page itself, and everything that is the same in
 * every app, is in the AboutKit project (../AboutKit); change it there, not here.
 */
val AppAbout = AboutApp(
    name = "CodeDeck",
    glyph = "▦",
    supportLine = "If CodeDeck saved you some typing, a small gift keeps these apps free.",
    // Newest first. Add a Release at the top with every version bump.
    changelog = listOf(
        Release(
            "1.1.1", "December 2026", "Hardus Bouwer",
            listOf("A new About page, with links to my other free apps and their source code on GitHub"),
        ),
        Release(
            "1.1", "December 2026", "Reported by Hardus Bouwer",
            listOf(
                "A second code reader takes over when the first finds nothing, so worn or badly printed codes, like the QR code on a Pick n Pay asap! parcel label, now scan",
                "Zooms in by itself when a code is too small or far away to read",
                "Choosing a picture uses both readers too",
            ),
        ),
        Release(
            "1.0", "December 2026", "Hardus Bouwer",
            listOf(
                "Scans QR codes and barcodes live with the camera, with torch, tap to focus and pinch to zoom",
                "Reads white-on-black QR codes too, and finds every code in a picture you choose",
                "Shows exactly what a code holds before anything opens, and warns about look-alike website names",
                "Links, Wi-Fi networks, contacts, phone numbers, messages, places and product codes each get their own actions",
                "Batch mode counts what you scan and saves it as a CSV file",
                "History with search and favourites",
                "Makes QR codes, Code 128 and EAN-13 barcodes to save or share",
                "English and Afrikaans, with no internet permission and no ads",
            ),
        ),
    ),
    // Every library in the release build. Check with
    // `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`.
    licences = listOf(
        LicenceGroup(
            "It's built on these open-source libraries, under the Apache License 2.0 unless another licence is named:",
            listOf(
                Library("Jetpack Compose UI and Foundation", "Google (AndroidX)", "1.12.1"),
                Library("Compose Material 3", "Google (AndroidX)", "1.4.0"),
                Library("AndroidX Core", "Google (AndroidX)", "1.19.1"),
                Library("AndroidX AppCompat", "Google (AndroidX)", "1.8.0"),
                Library("AndroidX Activity", "Google (AndroidX)", "1.13.0"),
                Library("AndroidX Lifecycle and ViewModel", "Google (AndroidX)", "2.11.0"),
                Library("CameraX", "Google (AndroidX)", "1.6.2"),
                Library("AndroidX Room and SQLite", "Google (AndroidX)", "2.8.5"),
                Library("AndroidX DataStore", "Google (AndroidX)", "1.3.0"),
                Library("AndroidX SavedState, Emoji2, Window, Media3 and other AndroidX support libraries", "Google (AndroidX)", ""),
                Library("Material icons (button icons)", "Google", ""),
                Library("ZXing core (makes the codes)", "ZXing authors", "3.5.4"),
                Library("zxing-cpp (reads the codes ML Kit misses)", "zxing-cpp authors", "3.2.1"),
                Library("Android DataTransport and Firebase components (used by ML Kit)", "Google", ""),
                Library("Guava, Dagger and annotation libraries", "Google", ""),
                Library("Kotlin standard library", "JetBrains", "2.4.21"),
                Library("Kotlin coroutines", "JetBrains", "1.9.0"),
                Library("Kotlin serialization core", "JetBrains", "1.7.3"),
                Library("Kotlin atomicfu", "JetBrains", "0.28.0"),
                Library("JetBrains Java annotations", "JetBrains", "23.0.0"),
                Library("Okio", "Square", "3.17.0"),
                Library("JSpecify, javax.inject and Jakarta Inject", "Their authors", ""),
                Library("libyuv, inside CameraX (BSD 3-Clause)", "The LibYuv Project Authors", ""),
                Library("Protocol Buffers, inside DataStore (BSD 3-Clause)", "Google", ""),
                Library("Checker Framework qualifiers (MIT)", "The Checker Framework developers", "3.43.0"),
            ),
            listOf(
                LicenceLink.APACHE,
                LicenceLink("Read the BSD and MIT licences", text = R.raw.bsd_mit, title = "BSD and MIT licences"),
            ),
        ),
        LicenceGroup(
            "Also built in, from Google. These are not open source. ML Kit reads codes on your phone; " +
                "it would normally send Google usage figures, but CodeDeck has no internet permission, so it can't.",
            listOf(
                Library("ML Kit barcode scanning (reads the codes)", "Google, ML Kit Terms of Service", "17.3.0"),
                Library("Play services base and tasks, ML Kit image", "Google, Android SDK License", ""),
            ),
            listOf(LicenceLink.ML_KIT, LicenceLink.ANDROID_SDK),
        ),
    ),
)
