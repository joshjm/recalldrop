package io.github.joshjm.recalldrop;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

final class MediaFolder {
    private static final String EXTERNAL_STORAGE = "com.android.externalstorage.documents";
    private static final String[] COLUMNS = {
            Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE
    };

    static Uri initialLocation(String saved) {
        if (saved == null) return DocumentsContract.buildDocumentUri(
                EXTERNAL_STORAGE, "primary:AnkiDroid/collection.media");
        Uri tree = Uri.parse(saved);
        return DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
    }

    static boolean isFilename(String name) {
        return !name.isEmpty() && !name.equals(".") && !name.equals("..") && !name.contains("/")
                && !name.contains("\\") && !name.contains(":") && name.indexOf('\0') < 0;
    }

    static String childId(String folder, String name) {
        if (!isFilename(name)) throw new IllegalArgumentException("Expected a media filename.");
        return folder + (folder.endsWith(":") || folder.endsWith("/") ? "" : "/") + name;
    }

    static Map<String, Uri> find(ContentResolver resolver, String saved, Set<String> names) {
        if (saved == null || names.isEmpty()) return Collections.emptyMap();
        Uri tree = Uri.parse(saved);
        String folder = DocumentsContract.getTreeDocumentId(tree);
        Map<String, Uri> files = new HashMap<>();
        // Android's external storage provider uses volume:path IDs. Other providers' IDs are opaque.
        if (EXTERNAL_STORAGE.equals(tree.getAuthority()) && folder.indexOf(':') > 0) {
            for (String name : names) {
                if (!isFilename(name)) continue;
                String id = childId(folder, name);
                Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                try (Cursor cursor = resolver.query(uri, COLUMNS, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst() && name.equals(cursor.getString(0))
                            && id.equals(cursor.getString(1)) && !Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                        files.put(name, uri);
                    }
                } catch (IllegalArgumentException missing) {
                    // A deleted child can fail the provider's tree check. Only report it as
                    // missing if the folder itself is still readable; keep the other clips.
                    Uri parent = DocumentsContract.buildDocumentUriUsingTree(tree, folder);
                    try (Cursor root = resolver.query(parent, COLUMNS, null, null, null)) {
                        if (root == null || !root.moveToFirst() || !Document.MIME_TYPE_DIR.equals(root.getString(2))) {
                            throw missing;
                        }
                    }
                }
            }
            return files;
        }

        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder);
        try (Cursor cursor = resolver.query(children, COLUMNS, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("Cannot open the media folder.");
            while (cursor.moveToNext()) {
                String name = cursor.getString(0);
                if (names.contains(name) && isFilename(name) && !Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                    files.put(name, DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(1)));
                    if (files.size() == names.size()) break;
                }
            }
        }
        return files;
    }
}
