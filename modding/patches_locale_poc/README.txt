Intentionally empty of .txt patch files.

This directory is the patches_dir for the Persian-locale POC build
(.github/workflows/build-persian-locale-poc.yml). Passing it to apply_patches.py
applies NO TextAsset replacements, so the game text stays pristine ENGLISH.
Persian is delivered instead through the native locale packs injected into
assets/cache/ (see build_persian_locale_packs.py + inject_locale_packs.py),
which is the architecture that satisfies "English build must contain no Persian"
and "switch language in Settings".

The font swaps (FONT_SWAPS in apply_patches.py) still apply, so Persian renders
with Vazirmatn; Vazirmatn carries full basic Latin, so English still renders.
