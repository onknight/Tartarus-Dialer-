# Tartarus Dialer
<p align="center">
  <img src="https://raw.githubusercontent.com/onknight/Tartarus-Dialer-/main/6540.jpg" alt="Tartarus Dialer Top Preview" width="400">
</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/onknight/Tartarus-Dialer-/main/Sanple.jpg" alt="Tartarus Dialer Preview" width="400">
</p>

**Onknight Studios** · Android (phones and tablets) · Java · no third-party libraries

A simple, accessible dialer: big photos of the people you call most, a plain dial pad, nothing else.
Full design brief: `docs/Tartarus-Dialer-Outline.txt`. Visual reference: `docs/mockup.jpg`.

## Status: Phase 3 + interface refresh (v0.3.1)

| Phase | Scope | State |
|---|---|---|
| 1 | Main screen, six favourite slots with photos, dial pad | Done |
| 2 | Contact picking, phonebook, direct calling | Done |
| 3 | Wallpaper selection and personalisation | **Done (this zip)** |
| 4 | Accessibility polish, tablet layouts, testing | |
| 5 | Default dialer role, incoming and in-call screens | |

### What works now
**Favourites**
- Tap an empty "+" slot to choose a contact from your phonebook.
- Tap a favourite to call them with one touch.
- **Edit** button (top right) turns on edit mode. Tap a favourite to: change contact, change photo, move earlier or later, or remove (with a confirmation). Tap **Done** to finish.
- Photo choices: the contact's own photo, a photo from the gallery (copied into the app's private storage as a small square, so it survives the original being deleted), or no photo (shows the initial).
- Edit mode also has the optional setting **Ask before calling a favourite** (off by default, so one-touch calling stays the default).

**Phonebook** (bottom button)
- Searchable list of all contacts with photos, large readable names and numbers.
- Search matches names or digits. Tap a contact to call.
- Also used as the contact picker for favourites.
- If contacts permission is refused, it explains why and offers "Allow contacts" or "Open settings".

**Recents** (bottom button)
- Your recent calls, newest first, with the contact's name and photo when they're in your phonebook.
- Each line says what kind of call it was: incoming, outgoing, **missed (in red)**, declined, blocked or voicemail. Several calls in a row from the same person are grouped, e.g. "Missed call (3)".
- Times are 12-hour with AM/PM: "Today 3:42 PM", "Yesterday 9:10 AM", a weekday for the last week, then a date like 12/05/26.
- Tap a line to call back (it asks first if **Ask before calling** is on). Private numbers can't be called back.
- Updates every time you come back to it. If call-history permission is refused, it explains why and offers "Allow call history", or "Use phone's call history" to open the phone's own list.

**Calling**
- CALL button and favourites place the call directly (needs the Call permission, asked on first use).
- If the permission is declined, the number is passed to the system dialer instead, so calling never just fails.

**Permissions requested:** `READ_CONTACTS` (phonebook and picking), `CALL_PHONE` (one-touch calls), `READ_CALL_LOG` (Recents). Nothing else, no internet.

**Wallpaper** (bottom button)
- Choose any photo from the gallery, drag to position it and pinch (or use the big + / - buttons) to zoom. The frame has exactly the shape of the phone screen, so what you see is what you get.
- **Darken background** slider keeps names and numbers readable. It cannot go below 25%, so text is never left unreadable. Applies to every screen.
- **Restore default background** (with confirmation) brings back the original look.
- The saved wallpaper is a private copy inside the app. Nothing is uploaded.

**Highlight colour** (same screen)
- Eight bright swatches plus a rainbow slider to mix your own. Rings, buttons and labels on every screen follow the choice immediately.
- Only bright shades are offered, so the interface can't become unreadable.

**Favourite photos are rounded squares** (the phonebook list keeps circles).

**Interface refresh (v0.3.1)**
- The main screen now fits without scrolling: photo and key sizes are worked out from the free space (and the phone's font size setting). It only scrolls if the phone's text and display size are set very large.
- The app name was removed from the main screen. It lives in **Edit > About Tartarus Dialer** along with the version and privacy promise.
- **Edit** moved to the bottom bar (Phonebook, Recents, Wallpaper, Edit). While editing, the dial pad is replaced by a short help panel with the "Ask before calling" option and About; the button turns into **Done**.
- Softer visuals: glass-style panels, lighter digits, shaded keys, a centred CALL button, round bottom-bar buttons.

### Still placeholder
- The default background is a generated gradient (`res/drawable/bg_default.xml`) until the real artwork is dropped in.
- The Wallpaper screen is portrait-only and panning needs a finger drag (zoom has buttons). Main screen and phonebook are not tuned for tablets yet (Phase 4).

## Build and run
1. Install Android Studio (current stable).
2. **File > Open** and choose this folder. Let Gradle sync (it downloads Gradle 8.9 on first sync, so it needs internet).
3. If sync says *Incompatible Gradle JVM version*: **Settings > Build Tools > Gradle > Gradle JDK**, choose **jbr-21** (anything from 17 to 21 works; JDK 25 does not).
4. Plug in the phone (USB debugging on) or use an emulator, then press Run.

The Gradle wrapper is included, so `./gradlew assembleDebug` also works from a terminal. GitHub builds a debug APK on every push (see `.github/workflows/build.yml`).

Config: AGP 8.7.3, compileSdk/targetSdk 35, minSdk 26, Java 17.
The code is written without an Android SDK to compile against, so a build error is possible. Send the error text and it gets fixed.

**Updating from Phase 1:** installing over an existing Phase 1 build is fine. The old sample favourites were never saved, so you start with six empty "+" slots.

## Things worth testing on a real phone
1. Add a favourite from the phonebook with a photo, one without a photo, and one with a gallery photo.
2. Reorder and remove in edit mode.
3. Tap a favourite: Call permission prompt the first time, then it should dial straight away.
4. Deny the Call permission and check it falls back to the system dialer.
5. Turn on "Ask before calling a favourite" and check the confirmation.
6. Phonebook search by name and by digits.
7. Deny Contacts permission and check the message and buttons.
8. Rotate the screen and increase Android font size and display size.
9. Switch TalkBack on and swipe through the main screen.
11. Pick a different highlight colour and check every screen follows it.
12. Edit > About shows the name and version.
10. Wallpaper: pick a bright photo, position and save it, then check text stays readable on the main screen and phonebook. Try the darkness slider, then Restore default.

## Using the real wallpaper as the built-in default
`docs/wallpaper-screenshot.jpg` is a phone screenshot (it has the title and status bar baked in), so it is not suitable as is. With a clean image:
1. Put it at `app/src/main/res/drawable-nodpi/wallpaper_default.jpg`.
2. In `activity_main.xml` and `activity_phonebook.xml`, on the `wallpaper` ImageView, replace `android:background="@drawable/bg_default"` with `android:src="@drawable/wallpaper_default"`.

(Users can already choose their own wallpaper in the app. This only changes what ships as the default.)

## Project layout
```
app/src/main/java/com/onknight/tartarusdialer/
  MainActivity.java       main screen: favourites grid, edit mode, keypad
  PhonebookActivity.java  searchable contact list (browse and pick modes)
  BaseCallActivity.java   shared: insets, permission-aware calling
  Favourite.java          one favourite slot (name, number, photos)
  FavouriteStore.java     local SharedPreferences storage for the six slots
  Settings.java           user preferences (confirm-before-calling, overlay, colour)
  Accent.java             highlight colour and the drawables built from it
  PhotoUtil.java          gallery photo decoding and private copies
  WallpaperActivity.java  wallpaper picker, position/zoom, darkness slider
  AppWallpaper.java       stores and applies the wallpaper and overlay
  CropView.java           drag and pinch cropping view
  AspectFrameLayout.java  frame with the phone screen's shape
app/src/main/res/
  layout/                 activity_main, activity_phonebook, item_favourite, item_contact
  drawable/               backgrounds, icons, photo rings
  values/                 colors, strings, theme
docs/                     brief, mockup, wallpaper reference
```

## Working together
Colours live in `values/colors.xml`, all user-facing text in `values/strings.xml`.
See `CONTRIBUTING.md` for branches and rules. Version history is in `CHANGELOG.md`.

## Licence
None yet: all rights reserved by Onknight Studios. Add a `LICENSE` file when you decide how to share it.

## Next up (Phase 4)
Accessibility pass (TalkBack, large font and display sizes, contrast), tablet and landscape layouts, and a wider device test.

## Known notes
- Dial pad letters follow the standard layout (7 = PQRS). The mockup image shows "PORS", an artefact of the mockup.
- A contact with several numbers appears once per number in the phonebook.

- Some phones add a dark or white outline around all text when **Settings > Accessibility > High contrast text** is on. That outline is drawn by Android, not by this app, and can make the interface look rougher than intended.
- If a wallpaper photo already has text in it (for example a screenshot), that text shows through behind the interface. Use a clean image.
