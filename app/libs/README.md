# Optional

TDLib now comes from Maven Central (`io.github.tdlib-android:core:0.1.4`, TDLib 1.8.71) —
nothing needs to be placed here. This folder is kept only if you prefer a local AAR:
drop it here and replace the Maven dependency in `app/build.gradle.kts` with
`implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))`.
