# imgwalker

An Android app that walks the web and shows the pictures it finds. Give it a web
page to start from, and it shows the images on that page one after the other,
then follows the links to the next pages and goes on from there.

The app is in English and Swedish and requires Android 7.0 (API 24) or newer.

## Use

Enter a full address, such as `https://www.louvre.fr`, and press **Start**. Tap
the picture to show or hide the menu bar.

Small icons and long, narrow banners are skipped, and each image is normally
shown only once. The app follows links to any site, including plain `http://`
ones, so there is no telling which pictures will turn up.

Under **Settings** you can change:

- **Default URL**: the address filled in when the app starts
- **Quickstart**: start walking from the default URL right away
- **Minimum show time**: how many seconds each image is shown at least

## Compile

You need:

- A full JDK, version 17 or newer (a runtime-only JRE is not enough). On
  Ubuntu: `sudo apt install openjdk-21-jdk`
- The Android SDK with platform API 37 and build tools 36.0.0. Install them
  with the SDK Manager in Android Studio, or on the command line:

  ```sh
  sdkmanager "platforms;android-37.0" "build-tools;36.0.0" "platform-tools"
  ```

Tell Gradle where the SDK is, either by setting `ANDROID_HOME` or by creating
a file named `local.properties` in the project root:

```properties
sdk.dir=/path/to/Android/Sdk
```

If you have several Java versions installed, point `JAVA_HOME` at the JDK.
Then build:

```sh
./gradlew assembleDebug
```

Gradle itself is downloaded automatically on the first run. The APK ends up in
`app/build/outputs/apk/debug/app-debug.apk`.

You can also open the project folder in Android Studio and build it there.

`./gradlew assembleRelease` builds a release APK. It is unsigned and must be
signed with your own key before it can be installed.

The unit tests are run with `./gradlew testDebugUnitTest`.

## Install

1. Enable **USB debugging** under Developer options on the phone and connect it
   to the computer.
2. Install the APK:

   ```sh
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   If this fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, a version signed
   with another key is already installed. Remove it first with
   `adb uninstall com.mozoft.imgwalker`.

## The original version

`legacy/` holds the original Eclipse project from 2011-2014, unchanged. It is
kept for reference only and is not part of the build.

## License

[MIT](LICENSE), except for code by others:

- `app/src/main/java/org/htmlcleaner` is HtmlCleaner by Vladimir Nikic et al.,
  under the BSD-style license at the top of its source files. `legacy/` contains
  a copy as well.
- The Android Market billing code in `legacy/` comes partly from the Android
  Open Source Project, under the Apache License 2.0, as noted in those files.
