package de.danoeh.antennapod.storage.database;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteDatabaseCorruptException;
import android.database.sqlite.SQLiteException;
import android.util.Log;

import java.io.File;

public final class DatabaseIntegrityChecker {
    private static final String TAG = "DatabaseIntegrity";
    public static final String WARNING_PENDING = "warningPending";

    public enum Result {
        OK, CORRUPT, UNKNOWN
    }

    private DatabaseIntegrityChecker() {
    }

    public static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(TAG, Context.MODE_PRIVATE);
    }

    public static void clearWarning(Context context) {
        getPreferences(context).edit().remove(WARNING_PENDING).apply();
    }

    static void report(Context context, Result result) {
        if (result == Result.CORRUPT) {
            getPreferences(context).edit().putBoolean(WARNING_PENDING, true).apply();
        } else if (result == Result.OK) {
            clearWarning(context);
        }
    }

    public static Result check(Context context) {
        Result result = checkFile(context);
        report(context, result);
        return result;
    }

    private static Result checkFile(Context context) {
        File file = context.getDatabasePath(PodDBAdapter.DATABASE_NAME);
        if (!file.exists()) {
            return Result.UNKNOWN;
        }
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY,
                database -> Log.e(TAG, "Database corruption detected"))) {
            return check(db);
        } catch (SQLiteDatabaseCorruptException e) {
            Log.e(TAG, "Database corruption detected while opening database", e);
            return Result.CORRUPT;
        } catch (SQLiteException e) {
            Log.w(TAG, "Could not open database for integrity check", e);
            return Result.UNKNOWN;
        }
    }

    static Result check(SQLiteDatabase db) {
        try (Cursor cursor = db.rawQuery("PRAGMA quick_check(1)", null)) {
            if (!cursor.moveToFirst()) {
                return Result.UNKNOWN;
            }
            return "ok".equals(cursor.getString(0)) && !cursor.moveToNext() ? Result.OK : Result.CORRUPT;
        } catch (SQLiteDatabaseCorruptException e) {
            Log.e(TAG, "Database corruption detected", e);
            return Result.CORRUPT;
        } catch (SQLiteException e) {
            Log.w(TAG, "Could not check database integrity", e);
            return Result.UNKNOWN;
        }
    }
}
