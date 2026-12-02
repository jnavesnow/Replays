plugins {
    id("com.android.application") version "9.5.1" apply false
    id("com.android.library") version "9.5.1" apply false
    id("com.google.gms.google-services") version "4.4.4" apply false
    id("org.jetbrains.kotlin.android") version "2.2.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}

tasks.register<Exec>("firebaseSetupCheck") {
    group = "verification"
    description = "Checks that firebase-tools is available via npx.cmd without requiring login."
    commandLine("cmd", "/c", "npx.cmd", "--yes", "firebase-tools", "--version")
}
