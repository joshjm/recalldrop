package io.github.joshjm.recalldrop;

import com.github.luben.zstd.Zstd;
import com.google.protobuf.CodedOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.*;

public class MediaCopiesTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");

    private static ByteArrayInputStream archive(byte[] index, byte[]... files) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("collection.anki2"));
            zip.write(42);
            for (int i = 0; i < files.length; i++) {
                zip.putNextEntry(new ZipEntry(Integer.toString(i)));
                zip.write(files[i]);
            }
            zip.putNextEntry(new ZipEntry("media"));
            zip.write(index);
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    private static byte[] modernIndex(String... names) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        CodedOutputStream index = CodedOutputStream.newInstance(bytes);
        for (String name : names) {
            ByteArrayOutputStream record = new ByteArrayOutputStream();
            CodedOutputStream item = CodedOutputStream.newInstance(record);
            item.writeString(1, name);
            item.writeUInt32(2, PNG.length);
            item.writeByteArray(3, MessageDigest.getInstance("SHA-1").digest(PNG));
            item.flush();
            index.writeByteArray(1, record.toByteArray());
        }
        index.flush();
        return Zstd.compress(bytes.toByteArray());
    }

    @Test public void addsLegacyAndModernPackagesWithoutExtractingOtherEntries() throws Exception {
        File root = folder.getRoot();
        byte[] old = "{\"1\":\"古い.png\"}".getBytes(StandardCharsets.UTF_8);
        assertEquals(1, MediaCopies.copy(root, archive(old, new byte[0], PNG)));
        assertEquals(1, MediaCopies.copy(root, archive(modernIndex("ignored.js", "new one.png"),
                new byte[0], Zstd.compress(PNG))));
        File[] batches = MediaCopies.batches(root);
        assertEquals(2, batches.length);
        assertArrayEquals(new String[]{"new one.png"}, batches[0].list());
        assertArrayEquals(PNG, Files.readAllBytes(new File(batches[0], "new one.png").toPath()));
        assertArrayEquals(new String[]{"古い.png"}, batches[1].list());
        MediaCopies.clear(root);
        assertEquals(0, MediaCopies.batches(root).length);
    }

    @Test public void aDamagedSecondFileCannotReplaceEarlierCopies() throws Exception {
        File root = folder.getRoot();
        MediaCopies.copy(root, archive("{\"0\":\"keep.png\"}".getBytes(StandardCharsets.UTF_8), PNG));
        byte[] altered = PNG.clone();
        altered[altered.length - 1] ^= 1;
        assertThrows(IOException.class, () -> MediaCopies.copy(root, archive(modernIndex("first.png", "keep.png"),
                Zstd.compress(PNG), Zstd.compress(altered))));
        assertEquals(1, MediaCopies.batches(root).length);
        File original = MediaCopies.batches(root)[0];
        assertArrayEquals(new String[]{"keep.png"}, original.list());
        assertArrayEquals(PNG, Files.readAllBytes(new File(original, "keep.png").toPath()));
        assertArrayEquals(new String[]{"media"}, root.list());
    }

    @Test public void anInterruptedCopyIsNeverVisibleAndCanBeCleanedUp() throws Exception {
        File root = folder.getRoot();
        Files.createDirectory(new File(root, "media").toPath());
        File staging = folder.newFolder("media-pending");
        Files.write(new File(staging, "hidden.png").toPath(), PNG);
        folder.newFile("media-import.tmp");
        assertEquals(0, MediaCopies.batches(root).length);
        MediaCopies.discardInterrupted(root);
        assertArrayEquals(new String[]{"media"}, root.list());
    }

    @Test public void rejectsPathsMissingMembersAndNonNumericMappingsBeforePublication() throws Exception {
        File root = folder.getRoot();
        for (String index : List.of("{\"0\":\"../other.png\"}", "{\"0\":\"/other.png\"}",
                "{\"collection.anki2\":\"bad.png\"}", "{\"42\":\"missing.png\"}",
                "{\"0\":\"ok.png\",\"0\":\"second.png\"}", "{\"0\":\"ignore.js\"}")) {
            assertThrows(IOException.class, () -> MediaCopies.copy(root,
                    archive(index.getBytes(StandardCharsets.UTF_8), PNG)));
            assertEquals(0, MediaCopies.batches(root).length);
        }
    }
}
