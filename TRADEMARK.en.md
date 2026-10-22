# Trademark & Brand Usage

## Project marks

- **Public repository name**: linyuan-muse
- **Name shown on the phone**: lin渊
- **Icon**: the author's own app icon (the "LC" mark)

The names and icon above (together, "the Project Marks") are owned by the author.

## Scope of the license

The code in this repository is licensed under [AGPL-3.0](LICENSE).

**AGPL-3.0 grants rights to use, modify, copy and distribute the code only. It does not
grant any right to the Project Marks.**

Open-sourcing code is not the same as giving up a trademark. This mirrors mainstream
projects (Rust, Firefox and Docker, among others, all reserve their marks separately).

## Permitted

- Reading, modifying, building and running the code
- Building a private version under your own name and icon
- Referring to the project by name in articles, tutorials or reviews, as factual description
- Stating that "this project is based on linyuan-muse"

## Not permitted

- Continuing to use the "lin渊" / "linyuan-muse" names or the author's icon in a derivative,
  a distribution, or a commercial product
- Using the Project Marks as the name, icon, domain or app-store listing of your own product
- Implying in any way that the author endorses your derivative
- Registering a trademark, trade name or domain that contains the Project Marks

## This repository contains no brand assets

- **Launcher icons**: `app/src/main/res/mipmap-*/ic_launcher.png` and
  `ic_launcher_foreground.png` are neutral placeholders (a dark rounded square with a hollow
  rounded frame) and **contain no letters or brand elements**. The adaptive icon at
  `mipmap-anydpi-v26/ic_launcher.xml` points at that same foreground image, so nothing else
  needs changing.
- **Screenshots**: the original device screenshots have been removed from the repository, and
  the READMEs no longer reference any of them.
- **Display name**: `app_name` in `app/src/main/res/values/strings.xml` is still `lin渊`.
  Replace it if you redistribute (see below).

## If you redistribute, replace the marks

1. Change `app_name` in `app/src/main/res/values/strings.xml`
2. Replace `ic_launcher.png` and `ic_launcher_foreground.png` in all five density folders
   - Sizes: mdpi 48 / hdpi 72 / xhdpi 96 / xxhdpi 144 / xxxhdpi 192 (px, square, PNG with alpha)
   - Keep roughly 25% safe padding inside the foreground image, otherwise the adaptive icon
     mask (circle / squircle) will crop it
3. To fully decouple from this project, also change `applicationId` and the package name.
   **Note** that this also renames the database and preference files, so existing users will
   lose data when upgrading. See the "About internal identifiers" section of the README.

## Contact

For commercial licensing or permission to use the marks, contact the author.