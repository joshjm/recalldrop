package io.github.joshjm.recalldrop;

import com.github.luben.zstd.ZstdInputStream;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.protobuf.CodedInputStream;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class MediaCopies {
    private static final long MIB = 1024L * 1024;
    private static final int MAX_ENTRIES = 100_000;
    private static final Pattern NUMBER = Pattern.compile("0|[1-9][0-9]{0,8}");
    private static final Pattern MEDIA = Pattern.compile(
            "(?i).+\\.(png|jpe?g|webp|gif|bmp|avif|mp3|ogg|oga|opus|m4a|aac|wav|flac)");

    private final ZipFile zip;
    private final File staging;
    private final Set<String> ids = new HashSet<>();
    private final byte[] buffer = new byte[32 * 1024];
    private long remaining = 2_048 * MIB;
    private int copied;

    private MediaCopies(ZipFile zip, File staging) {
        this.zip = zip;
        this.staging = staging;
    }

    static File[] batches(File root) {
        File dir = new File(root, "media");
        if (!dir.exists()) return new File[0];
        File[] batches = dir.listFiles(File::isDirectory);
        if (batches == null) throw new IllegalStateException("Cannot read copied media.");
        Arrays.sort(batches, Comparator.comparing(File::getName).reversed());
        return batches;
    }

    static synchronized void clear(File root) throws IOException {
        File media = new File(root, "media");
        File old = new File(root, "media-removed");
        delete(old);
        if (media.exists()) {
            Files.move(media.toPath(), old.toPath(), StandardCopyOption.ATOMIC_MOVE);
            delete(old);
        }
    }

    static synchronized void discardInterrupted(File root) throws IOException {
        Files.deleteIfExists(new File(root, "media-import.tmp").toPath());
        delete(new File(root, "media-pending"));
        delete(new File(root, "media-removed"));
    }

    private static void delete(File file) throws IOException {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException("Cannot remove copied media.");
            for (File child : children) delete(child);
        }
        Files.deleteIfExists(file.toPath());
    }

    static synchronized int copy(File root, InputStream input) throws IOException {
        File archive = new File(root, "media-import.tmp");
        File staging = new File(root, "media-pending");
        File media = new File(root, "media");
        discardInterrupted(root);
        Files.createDirectories(media.toPath());
        Files.createDirectory(staging.toPath());
        try {
            // SAF streams aren't necessarily seekable. Never extract the collection database.
            try (OutputStream out = Files.newOutputStream(archive.toPath())) {
                transfer(input, out, new byte[64 * 1024], 2_048 * MIB, null);
            }
            int count;
            try (ZipFile zip = new ZipFile(archive)) {
                count = new MediaCopies(zip, staging).extract();
            }
            Files.delete(archive.toPath());
            File[] existing = batches(root);
            long next = existing.length == 0 ? 1 : Long.parseLong(existing[0].getName()) + 1;
            File destination = new File(media, String.format(java.util.Locale.ROOT, "%012d", next));
            // A complete batch becomes visible in one rename, newest matching file first.
            Files.move(staging.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE);
            return count;
        } finally {
            Files.deleteIfExists(archive.toPath());
            delete(staging);
        }
    }

    private int extract() throws IOException {
        if (zip.size() > MAX_ENTRIES + 16) throw new IOException("Too many files in this deck.");
        Set<String> entries = new HashSet<>();
        var listing = zip.entries();
        while (listing.hasMoreElements()) {
            String key = listing.nextElement().getName();
            if (key.length() > 255 || !entries.add(key)) throw new IOException("Invalid or duplicate ZIP entries.");
        }
        ZipEntry index = zip.getEntry("media");
        if (index == null) throw new IOException("No media index. Export the deck with media included.");
        try (CheckedInputStream checked = checked(index, 16 * MIB);
             BufferedInputStream raw = new BufferedInputStream(checked)) {
            raw.mark(4);
            boolean modern = raw.read() == 0x28 && raw.read() == 0xb5 && raw.read() == 0x2f && raw.read() == 0xfd;
            raw.reset();
            if (modern) {
                try (ZstdInputStream decoded = new ZstdInputStream(raw)) {
                    decoded.setLongMax(26);
                    CodedInputStream proto = CodedInputStream.newInstance(decoded);
                    proto.setSizeLimit(16 * (int) MIB);
                    modern(proto);
                    if (decoded.read() != -1) throw new IOException("Deck media index is too large.");
                }
            } else {
                legacy(raw);
            }
            verify(index, checked);
        }
        if (copied == 0) throw new IOException("No supported audio or images. Export the deck with media included.");
        return copied;
    }

    private void legacy(InputStream stream) throws IOException {
        JsonReader json = new JsonReader(new InputStreamReader(stream, StandardCharsets.UTF_8.newDecoder()));
        json.setStrictness(Strictness.STRICT);
        if (json.peek() != JsonToken.BEGIN_OBJECT) throw new IOException("Invalid deck media index.");
        json.beginObject();
        while (json.hasNext()) {
            String id = json.nextName();
            if (json.peek() != JsonToken.STRING) throw new IOException("Invalid deck media filename.");
            entry(id, json.nextString(), -1, null);
        }
        json.endObject();
        if (json.peek() != JsonToken.END_DOCUMENT) throw new IOException("Invalid deck media index.");
    }

    // Anki MediaEntries: repeated field 1 with name (1), byte count (2), SHA-1 (3).
    // Modern ZIP member numbers are the positions in this list, including skipped files.
    private void modern(CodedInputStream proto) throws IOException {
        int position = 0;
        while (!proto.isAtEnd()) {
            int tag = proto.readTag();
            if (tag != 10) {
                if (!proto.skipField(tag)) throw new IOException("Invalid media index.");
                continue;
            }
            int length = proto.readUInt32();
            if (length < 0 || length > 4096) throw new IOException("Invalid media record length.");
            int limit = proto.pushLimit(length);
            String name = "";
            long size = 0;
            byte[] digest = null;
            while (proto.getBytesUntilLimit() > 0) {
                int field = proto.readTag();
                switch (field) {
                    case 10 -> name = proto.readStringRequireUtf8();
                    case 16 -> size = Integer.toUnsignedLong(proto.readUInt32());
                    case 26 -> digest = proto.readByteArray();
                    default -> {
                        if (!proto.skipField(field)) throw new IOException("Invalid media record.");
                    }
                }
            }
            proto.popLimit(limit);
            if (digest == null || digest.length != 20) throw new IOException("Missing media checksum.");
            entry(Integer.toString(position++), name, size, digest);
        }
    }

    private void entry(String id, String name, long size, byte[] checksum) throws IOException {
        if (!NUMBER.matcher(id).matches() || !ids.add(id) || ids.size() > MAX_ENTRIES
                || name.length() > 255 || !MediaFolder.isFilename(name)
                || name.getBytes(StandardCharsets.UTF_8).length > 255) {
            throw new IOException("Invalid filename or entry in the deck media index.");
        }
        if (!MEDIA.matcher(name).matches()) return;
        ZipEntry entry = zip.getEntry(id);
        if (entry == null || !entry.getName().equals(id)) throw new IOException("A media file is missing from this deck.");
        long max = Math.min(remaining, 64 * MIB);
        if (size > max) throw new IOException("This deck exceeds the media size limit.");
        File file = new File(staging, name);
        if (!file.createNewFile()) throw new IOException("Duplicate filename in the deck media index.");
        MessageDigest digest = sha1();
        try (CheckedInputStream raw = checked(entry, 68 * MIB);
             InputStream in = checksum == null ? raw : new ZstdInputStream(raw).setLongMax(26);
             OutputStream out = Files.newOutputStream(file.toPath())) {
            long bytes = transfer(in, out, buffer, max, digest);
            verify(entry, raw);
            if (bytes == 0 || (checksum != null && (size != bytes || !Arrays.equals(checksum, digest.digest())))) {
                throw new IOException("Damaged media in the deck. Choose a fresh export.");
            }
            remaining -= bytes;
        }
        copied++;
    }

    private CheckedInputStream checked(ZipEntry entry, long max) throws IOException {
        if (entry.getSize() < 0 || entry.getSize() > max) throw new IOException("Deck media entry is too large.");
        // A ZIP header's claimed size alone is not an output bound.
        return new CheckedInputStream(zip.getInputStream(entry), new CRC32()) {
            private long remaining = entry.getSize();

            @Override public int read(byte[] bytes, int offset, int length) throws IOException {
                int n = super.read(bytes, offset, length);
                if (n > 0 && (remaining -= n) < 0) throw new IOException("Invalid ZIP entry size.");
                if (n == -1 && remaining != 0) throw new IOException("Truncated ZIP entry.");
                return n;
            }
        };
    }

    private static void verify(ZipEntry entry, CheckedInputStream stream) throws IOException {
        if (entry.getCrc() != stream.getChecksum().getValue()) throw new IOException("Damaged deck package.");
    }

    private static long transfer(InputStream in, OutputStream out, byte[] buffer, long max, MessageDigest digest)
            throws IOException {
        long total = 0;
        int n;
        while ((n = in.read(buffer)) != -1) {
            total += n;
            if (total > max) throw new IOException("Package or extracted media exceeds the size limit.");
            if (digest != null) digest.update(buffer, 0, n);
            out.write(buffer, 0, n);
        }
        return total;
    }

    private static MessageDigest sha1() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
