package com.onknight.tartarusdialer;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores the six favourite slots in local SharedPreferences. Nothing leaves the device. */
final class FavouriteStore {

    static final int SLOTS = 6;

    private static final String PREFS = "tartarus_favourites";

    private final SharedPreferences prefs;

    FavouriteStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Returns exactly SLOTS entries; an unused slot is null. */
    Favourite[] load() {
        Favourite[] out = new Favourite[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            String name = prefs.getString("name_" + i, null);
            if (name != null && !name.isEmpty()) {
                out[i] = new Favourite(
                        name,
                        prefs.getString("number_" + i, ""),
                        prefs.getString("photo_" + i, null),
                        prefs.getString("contact_photo_" + i, null));
            }
        }
        return out;
    }

    /** Saves all slots at once (null or empty entries clear the slot). */
    void saveAll(Favourite[] favourites) {
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < SLOTS; i++) {
            Favourite f = (favourites != null && i < favourites.length) ? favourites[i] : null;
            if (f == null || f.isEmpty()) {
                e.remove("name_" + i).remove("number_" + i)
                        .remove("photo_" + i).remove("contact_photo_" + i);
            } else {
                e.putString("name_" + i, f.name);
                e.putString("number_" + i, f.number);
                putOrRemove(e, "photo_" + i, f.photoUri);
                putOrRemove(e, "contact_photo_" + i, f.contactPhotoUri);
            }
        }
        e.apply();
    }

    private static void putOrRemove(SharedPreferences.Editor e, String key, String value) {
        if (value != null) {
            e.putString(key, value);
        } else {
            e.remove(key);
        }
    }
}
