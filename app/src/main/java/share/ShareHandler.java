package share;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;

import com.android.launcher66.LauncherApplication;

public class ShareHandler {
    public static final Uri URI = Uri.parse("content://com.syu.ms.provider");

    public static int getInt(ContentResolver resolver, int key, int valueIfNotFound) {
        // The FYT unit's own provider: anywhere else the lookup only logs "Failed to find
        // provider info for com.syu.ms.provider".
        if (!LauncherApplication.isFytDevice()) {
            return valueIfNotFound;
        }
        if (resolver == null) return valueIfNotFound;
        try (Cursor cursor = resolver.query(URI, null, Integer.toString(key), null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getInt(0);
        } catch (RuntimeException unavailable) {
            android.util.Log.w("FytConfig", "Provider unavailable for key " + key, unavailable);
        }
        return valueIfNotFound;
    }
}
