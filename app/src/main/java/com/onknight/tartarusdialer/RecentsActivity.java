package com.onknight.tartarusdialer;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Recents: the phone's call history, newest first.
 *
 * Calls in a row from the same number of the same kind are shown as one line with a count,
 * e.g. "Missed call (3)". Tapping a line calls that number back.
 * Times are 12-hour with AM/PM; older dates are month-first (12/05/26).
 */
public class RecentsActivity extends BaseCallActivity {

    private static final int REQ_CALL_LOG = 300;
    /** How many call-log rows to read. Enough history without slowing older phones. */
    private static final int MAX_ROWS = 300;
    private static final int MISSED_COLOUR = 0xFFFF7A7A;

    private boolean permanentlyDenied;

    private final List<Entry> entries = new ArrayList<>();
    private RecentsAdapter adapter;

    private View message;
    private TextView messageText;
    private Button messageButton;
    private Button messageButton2;

    /** One line in the list (one or more calls grouped together). */
    private static final class Entry {
        final String number;   // empty for private / unknown numbers
        final String name;     // contact name, or null
        final String thumb;    // contact photo, or null
        final int type;
        final long date;       // most recent call in the group
        int count = 1;

        Entry(String number, String name, String thumb, int type, long date) {
            this.number = number;
            this.name = name;
            this.thumb = thumb;
            this.type = type;
            this.date = date;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupEdgeToEdge();
        setContentView(R.layout.activity_recents);
        applyInsets(findViewById(R.id.root), findViewById(R.id.content));
        Accent.apply(findViewById(R.id.root));

        message = findViewById(R.id.message);
        messageText = findViewById(R.id.messageText);
        messageButton = findViewById(R.id.messageButton);
        messageButton2 = findViewById(R.id.messageButton2);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        adapter = new RecentsAdapter();
        ListView list = findViewById(R.id.list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> onEntryTapped(entries.get(position)));

        messageButton.setOnClickListener(v -> {
            if (permanentlyDenied) {
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            } else {
                requestPermissions(new String[]{Manifest.permission.READ_CALL_LOG}, REQ_CALL_LOG);
            }
        });
        messageButton2.setOnClickListener(v -> openSystemCallHistory());

        // With permission, onResume() loads the list (it runs right after onCreate).
        if (!hasCallLogPermission()) {
            showPermissionMessage();
            requestPermissions(new String[]{Manifest.permission.READ_CALL_LOG}, REQ_CALL_LOG);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppWallpaper.apply(this, (ImageView) findViewById(R.id.wallpaper), findViewById(R.id.scrim));
        // Refresh every time, so a call just made or missed shows up when coming back.
        if (hasCallLogPermission()) {
            loadCalls();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        if (requestCode == REQ_CALL_LOG) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadCalls();
            } else {
                permanentlyDenied =
                        !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG);
                showPermissionMessage();
            }
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private boolean hasCallLogPermission() {
        return checkSelfPermission(Manifest.permission.READ_CALL_LOG)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasContactsPermission() {
        return checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    // ---------------------------------------------------------------------------------------
    // Loading
    // ---------------------------------------------------------------------------------------

    private void loadCalls() {
        new Thread(() -> {
            final List<Entry> result = new ArrayList<>();
            final boolean contacts = hasContactsPermission();
            final Map<String, String[]> lookups = new HashMap<>();   // number -> {name, thumb}
            Cursor c = null;
            try {
                c = getContentResolver().query(
                        CallLog.Calls.CONTENT_URI,
                        new String[]{
                                CallLog.Calls.NUMBER,
                                CallLog.Calls.CACHED_NAME,
                                CallLog.Calls.TYPE,
                                CallLog.Calls.DATE,
                                CallLog.Calls.NUMBER_PRESENTATION
                        },
                        null, null,
                        CallLog.Calls.DATE + " DESC");
                if (c != null) {
                    int rows = 0;
                    Entry last = null;
                    while (c.moveToNext() && rows++ < MAX_ROWS) {
                        String number = c.getString(0);
                        int presentation = c.getInt(4);
                        if (number == null || presentation != CallLog.Calls.PRESENTATION_ALLOWED) {
                            number = "";
                        }
                        number = number.trim();
                        int type = c.getInt(2);
                        long date = c.getLong(3);

                        // Group back-to-back calls from the same number of the same kind.
                        if (last != null && last.type == type && sameNumber(last.number, number)) {
                            last.count++;
                            continue;
                        }

                        String name = c.getString(1);
                        String thumb = null;
                        if (!number.isEmpty() && contacts) {
                            String[] found = lookups.get(number);
                            if (found == null) {
                                found = lookupContact(number);
                                lookups.put(number, found);
                            }
                            if (found[0] != null) {
                                name = found[0];
                            }
                            thumb = found[1];
                        }
                        if (name != null && name.trim().isEmpty()) {
                            name = null;
                        }
                        last = new Entry(number, name, thumb, type, date);
                        result.add(last);
                    }
                }
            } catch (SecurityException e) {
                // Permission was revoked while loading; the message below covers it.
            } catch (RuntimeException e) {
                // Some phones' call-log providers lack a column; show what we have.
            } finally {
                if (c != null) {
                    c.close();
                }
            }
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                entries.clear();
                entries.addAll(result);
                adapter.notifyDataSetChanged();
                if (entries.isEmpty()) {
                    messageText.setText(R.string.recents_empty);
                    messageButton.setVisibility(View.GONE);
                    messageButton2.setVisibility(View.GONE);
                    message.setVisibility(View.VISIBLE);
                } else {
                    message.setVisibility(View.GONE);
                }
            });
        }).start();
    }

    private static boolean sameNumber(String a, String b) {
        return a.replaceAll("[^0-9+]", "").equals(b.replaceAll("[^0-9+]", ""));
    }

    /** Returns {name, photoThumbnailUri} for a number, either may be null. */
    private String[] lookupContact(String number) {
        Cursor c = null;
        try {
            Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(number));
            c = getContentResolver().query(uri, new String[]{
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
            }, null, null, null);
            if (c != null && c.moveToFirst()) {
                return new String[]{c.getString(0), c.getString(1)};
            }
        } catch (RuntimeException e) {
            // Fall through: no contact details.
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return new String[]{null, null};
    }

    private void showPermissionMessage() {
        entries.clear();
        adapter.notifyDataSetChanged();
        messageText.setText(R.string.recents_need_permission);
        messageButton.setText(permanentlyDenied ? R.string.phonebook_open_settings
                : R.string.recents_allow);
        messageButton.setVisibility(View.VISIBLE);
        messageButton2.setVisibility(View.VISIBLE);
        message.setVisibility(View.VISIBLE);
    }

    /** Fallback: the phone's own call history, for people who don't allow call-log access. */
    private void openSystemCallHistory() {
        Intent[] tries = {
                new Intent(Intent.ACTION_VIEW, CallLog.Calls.CONTENT_URI),
                new Intent(Intent.ACTION_DIAL)
        };
        for (Intent i : tries) {
            try {
                startActivity(i);
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
                // try the next one
            }
        }
        toast(R.string.toast_no_app);
    }

    // ---------------------------------------------------------------------------------------
    // Actions
    // ---------------------------------------------------------------------------------------

    private void onEntryTapped(Entry e) {
        if (e.number.isEmpty()) {
            toast(R.string.toast_private_number);
            return;
        }
        callNumber(e.name, e.number, Settings.confirmFavouriteCalls(this));
    }

    // ---------------------------------------------------------------------------------------
    // Text helpers
    // ---------------------------------------------------------------------------------------

    private String typeLabel(int type) {
        switch (type) {
            case CallLog.Calls.INCOMING_TYPE:
            case CallLog.Calls.ANSWERED_EXTERNALLY_TYPE:
                return getString(R.string.recents_incoming);
            case CallLog.Calls.OUTGOING_TYPE:
                return getString(R.string.recents_outgoing);
            case CallLog.Calls.MISSED_TYPE:
                return getString(R.string.recents_missed);
            case CallLog.Calls.VOICEMAIL_TYPE:
                return getString(R.string.recents_voicemail);
            case CallLog.Calls.REJECTED_TYPE:
                return getString(R.string.recents_declined);
            case CallLog.Calls.BLOCKED_TYPE:
                return getString(R.string.recents_blocked);
            default:
                return getString(R.string.recents_call);
        }
    }

    /** "Today 3:42 PM", "Yesterday 9:10 AM", "Monday 1:15 PM", or "12/05/26 1:15 PM". */
    private String whenLabel(long millis) {
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(millis);
        String time = new SimpleDateFormat("h:mm a", Locale.US).format(new Date(millis));

        Calendar startOfToday = (Calendar) now.clone();
        startOfToday.set(Calendar.HOUR_OF_DAY, 0);
        startOfToday.set(Calendar.MINUTE, 0);
        startOfToday.set(Calendar.SECOND, 0);
        startOfToday.set(Calendar.MILLISECOND, 0);
        long dayMs = 24L * 60 * 60 * 1000;
        long today = startOfToday.getTimeInMillis();

        if (millis >= today) {
            return getString(R.string.recents_today, time);
        } else if (millis >= today - dayMs) {
            return getString(R.string.recents_yesterday, time);
        } else if (millis >= today - 6 * dayMs) {
            String day = new SimpleDateFormat("EEEE", Locale.getDefault()).format(new Date(millis));
            return day + " " + time;
        }
        return new SimpleDateFormat("MM/dd/yy", Locale.US).format(new Date(millis)) + " " + time;
    }

    // ---------------------------------------------------------------------------------------
    // List adapter
    // ---------------------------------------------------------------------------------------

    private final class RecentsAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Entry getItem(int position) {
            return entries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_recent, parent, false);
            Entry e = getItem(position);

            String title;
            if (e.number.isEmpty()) {
                title = getString(R.string.recents_private);
            } else {
                title = e.name != null ? e.name : e.number;
            }
            TextView nameView = v.findViewById(R.id.recentName);
            nameView.setText(title);

            String kind = typeLabel(e.type);
            if (e.count > 1) {
                kind = kind + " (" + e.count + ")";
            }
            boolean missed = e.type == CallLog.Calls.MISSED_TYPE;
            TextView kindView = v.findViewById(R.id.recentKind);
            kindView.setText(kind);
            kindView.setTextColor(missed ? MISSED_COLOUR : getColor(R.color.text_secondary));
            nameView.setTextColor(missed ? MISSED_COLOUR : getColor(R.color.text_primary));

            ((TextView) v.findViewById(R.id.recentWhen)).setText(whenLabel(e.date));

            // Show the number under the name when the name is a contact's.
            TextView numberView = v.findViewById(R.id.recentNumber);
            boolean showNumber = e.name != null && !e.number.isEmpty();
            numberView.setVisibility(showNumber ? View.VISIBLE : View.GONE);
            numberView.setText(e.number);

            ImageView photo = v.findViewById(R.id.recentPhoto);
            TextView initial = v.findViewById(R.id.recentInitial);
            photo.setImageDrawable(null);
            boolean hasPhoto = false;
            if (e.thumb != null) {
                photo.setImageURI(Uri.parse(e.thumb));
                hasPhoto = photo.getDrawable() != null;
            }
            initial.setVisibility(hasPhoto ? View.GONE : View.VISIBLE);
            initial.setText(e.name != null ? Favourite.initialOf(e.name) : "#");

            v.setContentDescription(getString(R.string.cd_recent_row, title, kind, whenLabel(e.date)));
            Accent.apply(v);
            return v;
        }
    }
}
