package com.onknight.tartarusdialer;

/** One favourite contact slot. Immutable. */
final class Favourite {

    final String name;            // Display name shown under the photo.
    final String number;          // Phone number to call.
    final String photoUri;        // Photo currently shown (contact photo or private copy); null = initial letter.
    final String contactPhotoUri; // The contact's own photo, kept so the user can switch back to it.

    Favourite(String name, String number, String photoUri, String contactPhotoUri) {
        this.name = name;
        this.number = number == null ? "" : number;
        this.photoUri = photoUri;
        this.contactPhotoUri = contactPhotoUri;
    }

    boolean isEmpty() {
        return name == null || name.isEmpty();
    }

    boolean hasNumber() {
        return !number.isEmpty();
    }

    /** Same favourite with a different displayed photo (null clears it). */
    Favourite withPhoto(String newPhotoUri) {
        return new Favourite(name, number, newPhotoUri, contactPhotoUri);
    }

    /** First letter of a name, upper-cased, for the placeholder avatar. */
    static String initialOf(String name) {
        if (name == null) {
            return "?";
        }
        String trimmed = name.trim();
        return trimmed.isEmpty() ? "?" : trimmed.substring(0, 1).toUpperCase();
    }
}
