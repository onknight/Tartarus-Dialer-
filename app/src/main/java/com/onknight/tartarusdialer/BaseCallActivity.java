package com.onknight.tartarusdialer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Toast;

/**
 * Shared behaviour for Tartarus screens: edge-to-edge layout and permission-aware calling.
 *
 * Calling: places the call directly when the CALL_PHONE permission is granted. If the user
 * declines, the number is handed to the system dialer instead, so calling never just fails.
 */
abstract class BaseCallActivity extends Activity {

    private static final int REQ_CALL = 100;

    private String pendingNumber;

    // ---------------------------------------------------------------------------------------
    // Layout
    // ---------------------------------------------------------------------------------------

    /** Call before setContentView(). */
    protected void setupEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
    }

    /** Keeps {@code target} clear of system bars, the camera cut-out and the keyboard. */
    protected void applyInsets(final View root, final View target) {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int l;
            int t;
            int r;
            int b;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                l = bars.left;
                t = bars.top;
                r = bars.right;
                b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            target.setPadding(l, t, r, b);
            target.post(this::onInsetsApplied);
            return insets;
        });
    }

    /** Called after the system-bar padding changed. Screens that size themselves can override. */
    protected void onInsetsApplied() {
    }

    // ---------------------------------------------------------------------------------------
    // Calling
    // ---------------------------------------------------------------------------------------

    /**
     * Calls a number. When {@code confirm} is true the user is asked "Call X?" first.
     *
     * @param name display name for the confirmation, may be null
     */
    protected final void callNumber(String name, final String number, boolean confirm) {
        if (!confirm) {
            startCall(number);
            return;
        }
        String who = (name == null || name.isEmpty()) ? number : name;
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(getString(R.string.confirm_call_title, who))
                .setPositiveButton(R.string.call_action, (d, w) -> startCall(number))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void startCall(String number) {
        if (checkSelfPermission(Manifest.permission.CALL_PHONE)
                == PackageManager.PERMISSION_GRANTED) {
            placeCall(number);
        } else {
            pendingNumber = number;
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQ_CALL);
        }
    }

    private void placeCall(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)));
        } catch (SecurityException | ActivityNotFoundException e) {
            openDialer(number);
        }
    }

    /** Opens the system dialer with the number filled in (no permission needed). */
    protected final void openDialer(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
        } catch (ActivityNotFoundException e) {
            toast(R.string.toast_no_app);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        if (requestCode == REQ_CALL) {
            String number = pendingNumber;
            pendingNumber = null;
            if (number == null) {
                return;
            }
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                placeCall(number);
            } else {
                toast(R.string.toast_call_permission);
                openDialer(number);
            }
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    protected final void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }
}
