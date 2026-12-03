package com.livepodcastvideo;

import android.net.Uri;

import java.util.ArrayList;

/** RAM only. Never written to disk, never persisted. Wiped on Destroy / app close. */
public final class Session {

    public static final ArrayList<String> COMMENTS = new ArrayList<>();
    public static Uri VIDEO = null;

    public static void wipe() {
        COMMENTS.clear();
        VIDEO = null;
    }

    private Session() { }
}
