package io.github.joshjm.recalldrop;

import android.content.ContentResolver;
import android.content.Context;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

final class MediaFolder {
    private static final String EXTERNAL_STORAGE = "com.android.externalstorage.documents";
    private static final String[] COLUMNS = {
            Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE
    };

    static Uri defaultLocation() {
        return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE, "primary:AnkiDroid/collection.media");
    }

    record Folder(Uri tree, String id, String label) {}

    static Folder resolve(ContentResolver resolver, Uri tree) {
        boolean granted = false;
        for (UriPermission permission : resolver.getPersistedUriPermissions()) {
            if (permission.isReadPermission() && tree.equals(permission.getUri())) {
                granted = true;
                break;
            }
        }
        if (!granted) throw new SecurityException("Folder access has expired. Choose the folder again.");
        String id = DocumentsContract.getTreeDocumentId(tree);
        Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, id);
        String label;
        try (Cursor cursor = resolver.query(root, COLUMNS, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst() || !Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                throw new IllegalStateException("Cannot open this folder. Choose a different folder.");
            }
            label = cursor.getString(0);
        }
        if ("AnkiDroid".equalsIgnoreCase(label)) {
            String child = collection(resolver, tree, id);
            if (child != null) return new Folder(tree, child, label + "/collection.media");
        }
        return new Folder(tree, id, label);
    }

    private static String collection(ContentResolver resolver, Uri tree, String id) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
        try (Cursor cursor = resolver.query(children, COLUMNS, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("Cannot read the AnkiDroid folder.");
            while (cursor.moveToNext()) {
                if ("collection.media".equals(cursor.getString(0)) && Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                    return cursor.getString(1);
                }
            }
        }
        return null;
    }

    static boolean isFilename(String name) {
        return !name.isEmpty() && !name.equals(".") && !name.equals("..") && !name.contains("/")
                && !name.contains("\\") && !name.contains(":") && name.indexOf('\0') < 0;
    }

    static String childId(String folder, String name) {
        if (!isFilename(name)) throw new IllegalArgumentException("Expected a media filename.");
        return folder + (folder.endsWith(":") || folder.endsWith("/") ? "" : "/") + name;
    }

    record Result(Map<String, Uri> files, String problem) {}

    static Result find(Context context, String saved, Set<String> names) {
        Map<String, Uri> files = new HashMap<>();
        String problem = null;
        if (saved != null) {
            ContentResolver resolver = context.getContentResolver();
            try {
                findLinked(resolver, resolve(resolver, Uri.parse(saved)), names, files);
            } catch (SecurityException | IllegalArgumentException | IllegalStateException
                     | UnsupportedOperationException | android.database.SQLException e) {
                problem = "Cannot read the linked folder. Choose it again or copy media from a deck.";
            }
        }
        if (!files.keySet().containsAll(names)) {
            for (File batch : MediaCopies.batches(context.getNoBackupFilesDir())) {
                for (String name : names) {
                    if (files.containsKey(name) || !isFilename(name)) continue;
                    File file = new File(batch, name);
                    if (file.isFile()) files.put(name, Uri.fromFile(file));
                }
                if (files.keySet().containsAll(names)) break;
            }
        }
        for (String name : names) {
            if (!files.containsKey(name)) {
                if (problem == null) problem = "Missing file: " + name;
                return new Result(files, problem);
            }
        }
        return new Result(files, null);
    }

    private static void findLinked(ContentResolver resolver, Folder linked, Set<String> names, Map<String, Uri> files) {
        Uri tree = linked.tree();
        String folder = linked.id();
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
            return;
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
    }
}
