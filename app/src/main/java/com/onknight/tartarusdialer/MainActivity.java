package com.onknight.tartarusdialer;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Main screen: six favourite slots, dial pad, and a bottom bar (Phonebook, Recents, Wallpaper,
 * Edit). Everything is sized to fit the screen without scrolling where possible.
 *
 * Normal mode: tap a favourite to call. Tap an empty slot to choose a contact for it.
 * Edit mode (the Edit button in the bottom bar): the dial pad is replaced by a short help panel,
 * and tapping a favourite lets you change its contact or photo, move it, or remove it.
 */
public class MainActivity extends BaseCallActivity {

    private static final int REQ_PICK_CONTACT = 1;
    private static final int REQ_GALLERY = 2;

    private static final String STATE_NUMBER = "number";
    private static final String STATE_SLOT = "pending_slot";
    private static final String STATE_EDITING = "editing";
    private static final int MAX_DIGITS = 32;

    /** {digit, letters shown under it}. */
    private static final String[][] KEYS = {
            {"1", ""}, {"2", "ABC"}, {"3", "DEF"},
            {"4", "GHI"}, {"5", "JKL"}, {"6", "MNO"},
            {"7", "PQRS"}, {"8", "TUV"}, {"9", "WXYZ"},
            {"*", ""}, {"0", "+"}, {"#", ""}
    };

    private final StringBuilder number = new StringBuilder();
    private final List<LinearLayout> keyRows = new ArrayList<>();
    private final List<Button> keyButtons = new ArrayList<>();

    private View root;
    private ScrollView scrollView;
    private TextView numberDisplay;
    private View dialPanel;
    private View editPanel;
    private View navEdit;
    private ImageView navEditIcon;
    private TextView navEditLabel;
    private LinearLayout favRow1;
    private LinearLayout favRow2;
    private ImageView wallpaperView;
    private View scrimView;

    private FavouriteStore store;
    private Favourite[] favourites;
    private boolean editing;
    private int pendingSlot = -1;

    private float density;
    private float screenWidthDp;
    private int photoPx;
    private int keyPx;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupEdgeToEdge();
        setContentView(R.layout.activity_main);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        density = dm.density;
        screenWidthDp = dm.widthPixels / dm.density;

        if (savedInstanceState != null) {
            String saved = savedInstanceState.getString(STATE_NUMBER);
            if (saved != null) {
                number.append(saved);
            }
            pendingSlot = savedInstanceState.getInt(STATE_SLOT, -1);
            editing = savedInstanceState.getBoolean(STATE_EDITING, false);
        }

        root = findViewById(R.id.root);
        scrollView = findViewById(R.id.scroll);
        numberDisplay = findViewById(R.id.numberDisplay);
        dialPanel = findViewById(R.id.dialPanel);
        editPanel = findViewById(R.id.editPanel);
        navEdit = findViewById(R.id.navEdit);
        navEditIcon = findViewById(R.id.navEditIcon);
        navEditLabel = findViewById(R.id.navEditLabel);
        favRow1 = findViewById(R.id.favRow1);
        favRow2 = findViewById(R.id.favRow2);
        wallpaperView = findViewById(R.id.wallpaper);
        scrimView = findViewById(R.id.scrim);

        applyInsets(root, scrollView);

        store = new FavouriteStore(this);
        favourites = store.load();

        // Starting sizes; fitToScreen() refines them once the real space is known.
        photoPx = dp(100);
        keyPx = dp(52);

        buildKeypad();
        bindControls();
        Accent.apply(root);
        updateEditUi();
        renderFavourites();
        refreshNumber();

        scrollView.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> fitToScreen());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Picks up wallpaper, overlay or colour changes made on the Wallpaper screen.
        AppWallpaper.apply(this, wallpaperView, scrimView);
        Accent.apply(root);
        updateEditUi();
        renderFavourites();
    }

    @Override
    protected void onInsetsApplied() {
        fitToScreen();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_NUMBER, number.toString());
        outState.putInt(STATE_SLOT, pendingSlot);
        outState.putBoolean(STATE_EDITING, editing);
    }

    // ---------------------------------------------------------------------------------------
    // Fitting everything on one screen
    // ---------------------------------------------------------------------------------------

    /**
     * Picks the photo size and key height so favourites, dial pad and bottom bar fit the space that
     * is actually available (phones differ in height, and users change font and display size).
     * Never smaller than a comfortable touch size; if even that does not fit, the screen scrolls.
     */
    private void fitToScreen() {
        int viewport = scrollView.getHeight() - scrollView.getPaddingTop()
                - scrollView.getPaddingBottom();
        if (viewport <= 0) {
            return;
        }
        float availDp = viewport / density;
        float fontScale = getResources().getConfiguration().fontScale;

        // Everything that is not a photo or a key, in dp (padding, labels, call button, bottom bar).
        float nameHeight = 44f * fontScale;
        float fixed = 265f + 2f * nameHeight + 20f * fontScale;

        float slotWidth = (screenWidthDp - 32f) / 3f;
        float photo = Math.max(64f, Math.min(slotWidth - 12f, 132f));
        float key = (availDp - fixed - 2f * photo) / 4f;
        if (key < 46f) {
            // Make room for comfortable keys by shrinking the photos a little.
            photo = Math.max(72f, photo - (46f - key) * 2f);
            key = (availDp - fixed - 2f * photo) / 4f;
        }
        key = Math.max(44f, Math.min(68f, key));

        int newPhoto = dp(photo);
        int newKey = dp(key);
        if (newKey != keyPx) {
            keyPx = newKey;
            applyKeySizes();
        }
        if (newPhoto != photoPx) {
            photoPx = newPhoto;
            renderFavourites();
        }
    }

    // ---------------------------------------------------------------------------------------
    // Favourites grid
    // ---------------------------------------------------------------------------------------

    /** Rebuilds the two favourite rows (3 + 3) from the current data. */
    private void renderFavourites() {
        favRow1.removeAllViews();
        favRow2.removeAllViews();
        for (int i = 0; i < FavouriteStore.SLOTS; i++) {
            LinearLayout row = i < 3 ? favRow1 : favRow2;
            View slot = getLayoutInflater().inflate(R.layout.item_favourite, row, false);
            bindSlot(slot, i);
            Accent.apply(slot);
            row.addView(slot);
        }
    }

    private void bindSlot(View slot, final int index) {
        Favourite fav = favourites[index];

        FrameLayout frame = slot.findViewById(R.id.photoFrame);
        ViewGroup.LayoutParams lp = frame.getLayoutParams();
        lp.width = photoPx;
        lp.height = photoPx;
        frame.setLayoutParams(lp);

        ImageView photo = slot.findViewById(R.id.photo);
        TextView initial = slot.findViewById(R.id.initial);
        TextView nameView = slot.findViewById(R.id.name);

        if (fav == null || fav.isEmpty()) {
            // Empty slot: a clear "+" so the screen never looks unfinished.
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = photoPx / 4;
            photo.setPadding(pad, pad, pad, pad);
            photo.setImageResource(R.drawable.ic_add);
            photo.setImageTintList(ColorStateList.valueOf(Accent.get(this)));
            initial.setVisibility(View.GONE);
            nameView.setText(R.string.add_favourite);
            slot.setContentDescription(getString(R.string.cd_add_favourite));
        } else {
            photo.setImageTintList(null);
            photo.setPadding(0, 0, 0, 0);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            boolean hasPhoto = false;
            if (fav.photoUri != null) {
                photo.setImageURI(Uri.parse(fav.photoUri));
                hasPhoto = photo.getDrawable() != null;
            } else {
                photo.setImageDrawable(null);
            }
            if (hasPhoto) {
                initial.setVisibility(View.GONE);
            } else {
                initial.setVisibility(View.VISIBLE);
                initial.setText(Favourite.initialOf(fav.name));
                initial.setTextSize(TypedValue.COMPLEX_UNIT_PX, photoPx * 0.42f);
            }
            nameView.setText(fav.name);
            slot.setContentDescription(getString(
                    editing ? R.string.cd_edit_favourite : R.string.cd_call_favourite, fav.name));
        }

        slot.setOnClickListener(v -> onSlotTapped(index));
    }

    private void onSlotTapped(int index) {
        Favourite fav = favourites[index];
        if (fav == null || fav.isEmpty()) {
            startPickContact(index);
        } else if (editing) {
            showEditDialog(index);
        } else if (!fav.hasNumber()) {
            toast(R.string.toast_no_number);
        } else {
            callNumber(fav.name, fav.number, Settings.confirmFavouriteCalls(this));
        }
    }

    private void saveAndRender() {
        store.saveAll(favourites);
        renderFavourites();
    }

    // ---------------------------------------------------------------------------------------
    // Edit mode
    // ---------------------------------------------------------------------------------------

    private void setEditing(boolean on) {
        editing = on;
        updateEditUi();
        renderFavourites();
    }

    private void updateEditUi() {
        dialPanel.setVisibility(editing ? View.GONE : View.VISIBLE);
        editPanel.setVisibility(editing ? View.VISIBLE : View.GONE);

        navEditLabel.setText(editing ? R.string.done : R.string.edit);
        navEditIcon.setImageResource(editing ? R.drawable.ic_check : R.drawable.ic_edit);
        navEditIcon.setBackground(Accent.circle(this, editing));
        navEditIcon.setImageTintList(ColorStateList.valueOf(
                editing ? Accent.ON_ACCENT : Accent.get(this)));
        navEdit.setContentDescription(getString(
                editing ? R.string.cd_done_button : R.string.cd_edit_button));
    }

    private void showEditDialog(final int index) {
        final Favourite fav = favourites[index];
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        labels.add(getString(R.string.edit_change_contact));
        actions.add(() -> startPickContact(index));

        labels.add(getString(R.string.edit_change_photo));
        actions.add(() -> showPhotoDialog(index));

        if (index > 0) {
            labels.add(getString(R.string.edit_move_earlier));
            actions.add(() -> swap(index, index - 1));
        }
        if (index < FavouriteStore.SLOTS - 1) {
            labels.add(getString(R.string.edit_move_later));
            actions.add(() -> swap(index, index + 1));
        }

        labels.add(getString(R.string.edit_remove));
        actions.add(() -> confirmRemove(index));

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(fav.name)
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void swap(int a, int b) {
        Favourite tmp = favourites[a];
        favourites[a] = favourites[b];
        favourites[b] = tmp;
        saveAndRender();
    }

    private void confirmRemove(final int index) {
        Favourite fav = favourites[index];
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(getString(R.string.remove_title, fav.name))
                .setMessage(R.string.remove_message)
                .setPositiveButton(R.string.remove_action, (d, w) -> {
                    PhotoUtil.deleteIfPrivate(this, favourites[index].photoUri);
                    favourites[index] = null;
                    saveAndRender();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showPhotoDialog(final int index) {
        final Favourite fav = favourites[index];
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        labels.add(getString(R.string.photo_gallery));
        actions.add(() -> startGallery(index));

        if (fav.contactPhotoUri != null && !fav.contactPhotoUri.equals(fav.photoUri)) {
            labels.add(getString(R.string.photo_contact));
            actions.add(() -> setPhoto(index, fav.contactPhotoUri));
        }
        if (fav.photoUri != null) {
            labels.add(getString(R.string.photo_none));
            actions.add(() -> setPhoto(index, null));
        }

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(getString(R.string.photo_dialog_title, fav.name))
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void setPhoto(int index, String newPhotoUri) {
        Favourite fav = favourites[index];
        if (fav == null) {
            return;
        }
        PhotoUtil.deleteIfPrivate(this, fav.photoUri);
        favourites[index] = fav.withPhoto(newPhotoUri);
        saveAndRender();
    }

    /** App name, version and the privacy promise. */
    private void showAbout() {
        String version = "";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            // Version is cosmetic.
        }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(R.string.app_name)
                .setMessage(getString(R.string.about_body, version))
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    // ---------------------------------------------------------------------------------------
    // Choosing a contact / photo
    // ---------------------------------------------------------------------------------------

    private void startPickContact(int index) {
        pendingSlot = index;
        Intent i = new Intent(this, PhonebookActivity.class);
        i.putExtra(PhonebookActivity.EXTRA_PICK_MODE, true);
        startActivityForResult(i, REQ_PICK_CONTACT);
    }

    private void startGallery(int index) {
        pendingSlot = index;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_GALLERY);
        } catch (ActivityNotFoundException e) {
            pendingSlot = -1;
            toast(R.string.toast_no_app);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        int slot = pendingSlot;
        pendingSlot = -1;
        if (resultCode != RESULT_OK || data == null || slot < 0 || slot >= FavouriteStore.SLOTS) {
            return;
        }

        if (requestCode == REQ_PICK_CONTACT) {
            String name = data.getStringExtra(PhonebookActivity.EXTRA_NAME);
            String num = data.getStringExtra(PhonebookActivity.EXTRA_NUMBER);
            String photo = data.getStringExtra(PhonebookActivity.EXTRA_PHOTO);
            if (name == null || name.isEmpty()) {
                return;
            }
            Favourite old = favourites[slot];
            if (old != null) {
                PhotoUtil.deleteIfPrivate(this, old.photoUri);
            }
            favourites[slot] = new Favourite(name, num, photo, photo);
            saveAndRender();
        } else if (requestCode == REQ_GALLERY) {
            Uri uri = data.getData();
            if (uri != null) {
                importPhotoAsync(slot, uri);
            }
        }
    }

    /** Copies and shrinks the chosen photo off the UI thread, then updates the slot. */
    private void importPhotoAsync(final int slot, final Uri source) {
        final Context app = getApplicationContext();
        new Thread(() -> {
            String imported = null;
            try {
                imported = PhotoUtil.importSquare(app, source);
            } catch (Exception ignored) {
                // Reported to the user below.
            }
            final String result = imported;
            if (result != null) {
                // Update storage directly so the result isn't lost if the screen was recreated.
                FavouriteStore s = new FavouriteStore(app);
                Favourite[] current = s.load();
                Favourite f = current[slot];
                if (f != null) {
                    PhotoUtil.deleteIfPrivate(app, f.photoUri);
                    current[slot] = f.withPhoto(result);
                    s.saveAll(current);
                } else {
                    PhotoUtil.deleteIfPrivate(app, result);
                }
            }
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                if (result == null) {
                    toast(R.string.toast_photo_failed);
                } else {
                    favourites = store.load();
                    renderFavourites();
                }
            });
        }).start();
    }

    // ---------------------------------------------------------------------------------------
    // Dial pad
    // ---------------------------------------------------------------------------------------

    /** Builds the 4 x 3 keypad. Row heights and digit sizes are set by applyKeySizes(). */
    private void buildKeypad() {
        LinearLayout keypad = findViewById(R.id.keypad);
        for (int r = 0; r < 4; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            keypad.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, keyPx));
            keyRows.add(row);
            for (int c = 0; c < 3; c++) {
                String[] k = KEYS[r * 3 + c];
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(dp(3), dp(2), dp(3), dp(2));
                Button key = makeKey(k[0], k[1]);
                keyButtons.add(key);
                row.addView(key, lp);
            }
        }
        applyKeySizes();
    }

    /** Resizes every key to the current key height (digit size follows the key size). */
    private void applyKeySizes() {
        for (LinearLayout row : keyRows) {
            ViewGroup.LayoutParams lp = row.getLayoutParams();
            lp.height = keyPx;
            row.setLayoutParams(lp);
        }
        for (Button b : keyButtons) {
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, keyPx * 0.46f);
        }
    }

    private Button makeKey(final String digit, String letters) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setTransformationMethod(null);          // keep spans/case exactly as written
        b.setBackgroundResource(R.drawable.bg_key);
        b.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        b.setIncludeFontPadding(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setTextColor(getColor(R.color.text_primary));

        SpannableStringBuilder sb = new SpannableStringBuilder(digit);
        if (!letters.isEmpty()) {
            int start = sb.length();
            sb.append('\n').append(letters);
            sb.setSpan(new RelativeSizeSpan(0.36f), start, sb.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(getColor(R.color.text_secondary)), start,
                    sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        b.setText(sb);

        // Spoken label for TalkBack.
        switch (digit) {
            case "*":
                b.setContentDescription(getString(R.string.cd_star));
                break;
            case "#":
                b.setContentDescription(getString(R.string.cd_pound));
                break;
            case "0":
                b.setContentDescription(getString(R.string.cd_zero));
                break;
            default:
                b.setContentDescription(digit);
        }

        b.setOnClickListener(v -> append(digit));
        if ("0".equals(digit)) {
            b.setOnLongClickListener(v -> {
                append("+");
                return true;
            });
        }
        return b;
    }

    private void bindControls() {
        View backspace = findViewById(R.id.backspace);
        backspace.setOnClickListener(v -> backspace());
        backspace.setOnLongClickListener(v -> {
            number.setLength(0);
            refreshNumber();
            return true;
        });

        findViewById(R.id.callButton).setOnClickListener(v -> {
            if (number.length() == 0) {
                toast(R.string.toast_enter_number_first);
            } else {
                callNumber(null, number.toString(), false);
            }
        });

        CheckBox confirm = findViewById(R.id.confirmCheck);
        confirm.setChecked(Settings.confirmFavouriteCalls(this));
        confirm.setOnCheckedChangeListener((b, checked) ->
                Settings.setConfirmFavouriteCalls(this, checked));

        findViewById(R.id.aboutButton).setOnClickListener(v -> showAbout());

        findViewById(R.id.navPhonebook).setOnClickListener(v ->
                startActivity(new Intent(this, PhonebookActivity.class)));
        // Recents still opens the system call log for now (our own list needs READ_CALL_LOG).
        findViewById(R.id.navRecents).setOnClickListener(v -> openRecents());
        findViewById(R.id.navWallpaper).setOnClickListener(v ->
                startActivity(new Intent(this, WallpaperActivity.class)));
        navEdit.setOnClickListener(v -> setEditing(!editing));
    }

    private void append(String s) {
        if (number.length() >= MAX_DIGITS) {
            return;
        }
        number.append(s);
        refreshNumber();
    }

    private void backspace() {
        if (number.length() > 0) {
            number.deleteCharAt(number.length() - 1);
            refreshNumber();
        }
    }

    private void refreshNumber() {
        numberDisplay.setText(number.toString());
    }

    private void openRecents() {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setType(CallLog.Calls.CONTENT_TYPE);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast(R.string.toast_no_app);
        }
    }

    private int dp(float value) {
        return Math.round(value * density);
    }
}
