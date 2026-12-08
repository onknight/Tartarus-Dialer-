# Changelog

## 0.4.0
- **Fixed:** the Recents button did nothing on many phones (including OnePlus/ColorOS). It asked Android for "any call log app", and most phones don't have one that answers.
- **Added:** Tartarus's own Recents screen: recent calls with names and photos, missed calls in red, grouped repeat calls, 12-hour times, tap to call back.
- **Added:** `READ_CALL_LOG` permission, asked the first time Recents opens. If refused, the screen offers to open the phone's own call history instead.

## 0.3.1
- Main screen fits without scrolling; sizes adapt to the phone.
- Edit moved to the bottom bar; edit mode replaces the dial pad with a help panel.
- App name moved to About (Edit > About Tartarus Dialer).
- Visual polish; highlight colour picker (swatches and custom slider).

## 0.3.0
- Wallpaper: choose, position and zoom a photo, darkness slider, restore default.
- Favourite photos are rounded squares.

## 0.2.0
- Favourites from contacts, photo choice, reorder and remove.
- Searchable phonebook, direct calling with permission fallback, optional confirm-before-call.

## 0.1.0
- First version: main screen, six favourite slots, dial pad.
