package com.onknight.tartarusdialer;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The phonebook: a searchable list of the user's Android contacts.
 *
 * Browse mode (opened from the main screen): tapping a contact calls them.
 * Pick mode (EXTRA_PICK_MODE): tapping a contact returns it to the caller, used to fill a
 * favourite slot.
 */
public class PhonebookActivity extends BaseCallActivity {

    static final String EXTRA_PICK_MODE = "pick_mode";
    static final String EXTRA_NAME = "name";
    static final String EXTRA_NUMBER = "number";
    static final String EXTRA_PHOTO = "photo";

    private static final int REQ_CONTACTS = 200;

    private boolean pickMode;
    private boolean loaded;
    private boolean permanentlyDenied;

    private final List<Entry> all = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private ContactAdapter adapter;

    private EditText search;
    private View message;
    private TextView messageText;
    private Button messageButton;

    /** One phone number of one contact. */
    private static final class Entry {
        final String name;
        final String number;
        final String thumb;   // small photo for the list
        final String photo;   // full photo, handed back when picking
        final String nameLower;
        final String digits;

        Entry(String name, String number, String thumb, String photo) {
            this.name = name;
            this.number = number;
            this.thumb = thumb;
            this.photo = photo;
            this.nameLower = name.toLowerCase(Locale.getDefault());
            this.digits = number.replaceAll("[^0-9+]", "");
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupEdgeToEdge();
        setContentView(R.layout.activity_phonebook);
        applyInsets(findViewById(R.id.root), findViewById(R.id.content));
        Accent.apply(findViewById(R.id.root));

        pickMode = getIntent().getBooleanExtra(EXTRA_PICK_MODE, false);
        if (pickMode) {
            ((TextView) findViewById(R.id.phonebookTitle)).setText(R.string.phonebook_pick_title);
        }

        search = findViewById(R.id.search);
        message = findViewById(R.id.message);
        messageText = findViewById(R.id.messageText);
        messageButton = findViewById(R.id.messageButton);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        adapter = new ContactAdapter();
        ListView list = findViewById(R.id.list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> onContactTapped(shown.get(position)));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter();
            }
        });

        messageButton.setOnClickListener(v -> {
            if (permanentlyDenied) {
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            } else {
                requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_CONTACTS);
            }
        });

        if (hasContactsPermission()) {
            loadContacts();
        } else {
            showPermissionMessage();
            requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_CONTACTS);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppWallpaper.apply(this, (ImageView) findViewById(R.id.wallpaper), findViewById(R.id.scrim));
        // Back from the system settings screen with permission now granted.
        if (!loaded && hasContactsPermission()) {
            loadContacts();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        if (requestCode == REQ_CONTACTS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadContacts();
            } else {
                permanentlyDenied =
                        !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS);
                showPermissionMessage();
            }
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private boolean hasContactsPermission() {
        return checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    // ---------------------------------------------------------------------------------------
    // Loading and filtering
    // ---------------------------------------------------------------------------------------

    private void loadContacts() {
        loaded = true;
        message.setVisibility(View.GONE);
        new Thread(() -> {
            final List<Entry> result = new ArrayList<>();
            Cursor c = null;
            try {
                c = getContentResolver().query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        new String[]{
                                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                                ContactsContract.CommonDataKinds.Phone.NUMBER,
                                ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                                ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                        },
                        null, null,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC");
                if (c != null) {
                    Set<String> seen = new HashSet<>();
                    while (c.moveToNext()) {
                        String number = c.getString(2);
                        if (number == null || number.trim().isEmpty()) {
                            continue;
                        }
                        String name = c.getString(1);
                        if (name == null || name.trim().isEmpty()) {
                            name = number;
                        }
                        // Skip exact duplicates (same contact listing the same number twice).
                        String key = c.getLong(0) + "|" + number.replaceAll("[^0-9+]", "");
                        if (seen.add(key)) {
                            result.add(new Entry(name.trim(), number.trim(), c.getString(3),
                                    c.getString(4)));
                        }
                    }
                }
            } catch (SecurityException e) {
                // Permission was revoked while loading; the message below covers it.
            } finally {
                if (c != null) {
                    c.close();
                }
            }
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                all.clear();
                all.addAll(result);
                applyFilter();
            });
        }).start();
    }

    private void applyFilter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        String qDigits = q.replaceAll("[^0-9+]", "");
        shown.clear();
        for (Entry e : all) {
            if (q.isEmpty() || e.nameLower.contains(q)
                    || (!qDigits.isEmpty() && e.digits.contains(qDigits))) {
                shown.add(e);
            }
        }
        adapter.notifyDataSetChanged();

        if (!shown.isEmpty()) {
            message.setVisibility(View.GONE);
        } else if (hasContactsPermission()) {
            messageText.setText(all.isEmpty() ? R.string.phonebook_no_contacts
                    : R.string.phonebook_no_matches);
            messageButton.setVisibility(View.GONE);
            message.setVisibility(View.VISIBLE);
        }
    }

    private void showPermissionMessage() {
        shown.clear();
        adapter.notifyDataSetChanged();
        messageText.setText(R.string.phonebook_need_permission);
        messageButton.setText(permanentlyDenied ? R.string.phonebook_open_settings
                : R.string.phonebook_allow);
        messageButton.setVisibility(View.VISIBLE);
        message.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------------------------------
    // Actions
    // ---------------------------------------------------------------------------------------

    private void onContactTapped(Entry e) {
        if (pickMode) {
            Intent result = new Intent();
            result.putExtra(EXTRA_NAME, e.name);
            result.putExtra(EXTRA_NUMBER, e.number);
            result.putExtra(EXTRA_PHOTO, e.photo);
            setResult(RESULT_OK, result);
            finish();
        } else {
            callNumber(e.name, e.number, false);
        }
    }

    // ---------------------------------------------------------------------------------------
    // List adapter
    // ---------------------------------------------------------------------------------------

    private final class ContactAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Entry getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_contact, parent, false);
            Entry e = getItem(position);

            ((TextView) v.findViewById(R.id.contactName)).setText(e.name);
            ((TextView) v.findViewById(R.id.contactNumber)).setText(e.number);

            ImageView photo = v.findViewById(R.id.contactPhoto);
            TextView initial = v.findViewById(R.id.contactInitial);
            photo.setImageDrawable(null);
            boolean hasPhoto = false;
            if (e.thumb != null) {
                photo.setImageURI(Uri.parse(e.thumb));
                hasPhoto = photo.getDrawable() != null;
            }
            initial.setVisibility(hasPhoto ? View.GONE : View.VISIBLE);
            initial.setText(Favourite.initialOf(e.name));

            v.setContentDescription(getString(R.string.cd_contact_row, e.name, e.number));
            Accent.apply(v);
            return v;
        }
    }
}
