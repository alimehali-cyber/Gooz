# Release builds use R8 (via proguard-android-optimize.txt) in full mode.
# Persistence is hand-written SQL with org.json; no runtime reflection into
# model classes, so no blanket keep rules are used. If a reflective consumer is
# ever introduced, keep exactly the members it touches, never the whole package.
