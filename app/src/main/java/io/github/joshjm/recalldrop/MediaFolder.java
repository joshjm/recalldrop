package io.github.joshjm.recalldrop;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

final class MediaFolder {
    static Uri initialLocation(String saved) {
        if (saved == null) return DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents", "primary:AnkiDroid/collection.media");
        Uri tree = Uri.parse(saved);
        return DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
    }

    static Map<String, Uri> find(ContentResolver resolver, String saved, Set<String> names) {
        if (saved == null || names.isEmpty()) return Collections.emptyMap();
        Uri tree = Uri.parse(saved);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        String[] columns = {DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID};
        Map<String, Uri> files = new HashMap<>();
        try (Cursor cursor = resolver.query(children, columns, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("Cannot open the media folder.");
            while (cursor.moveToNext()) {
                String name = cursor.getString(0);
                if (names.contains(name)) {
                    files.put(name, DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(1)));
                    if (files.size() == names.size()) break;
                }
            }
        }
        return files;
    }
}
