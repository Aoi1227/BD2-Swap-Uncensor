package local.bd2.costumes;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.BitSet;
import java.util.List;

/** Recognize a content-only rebuild of a reviewed Addressables layout. Never edit the input. */
final class CatalogLayout {
    private static final String STOCK = "762c846c1b9f8aea05468fb628ce1ac46d72ddc5a1f35f74d870e663eb1d2067";
    private static final byte[] BUILD = "61e82e05584c827220576d628a347623".getBytes(StandardCharsets.US_ASCII);
    private static final String LAYOUT = "72c2ea8584e1250823293ec67a44de0e79892389c84a441450e6abe28a772b8f";
    private static final String STOCK_24210 = "106a949119489da160b716ae952890509d0a18dea86aa895f01baa20c436e8d7";
    private static final byte[] BUILD_24210 = "61934cde24bff884f666e3f4b999e10d".getBytes(StandardCharsets.US_ASCII);
    private static final String LAYOUT_24210 = "0de8d2c0f02265be36da7a8b0715f3ea497c304db1f6b2ba5b8df9a098ab38ef";
    private static final byte[] SUFFIX = ".bundle".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] HASH = "\"m_Hash\":\"".getBytes(StandardCharsets.UTF_16LE);
    private static final byte[] SIZE = "\"m_BundleSize\":".getBytes(StandardCharsets.UTF_16LE);

    static boolean matches(String stock, byte[] catalog, List<CatalogPatch.Edit> edits) {
        boolean current = STOCK_24210.equals(stock);
        if (!current && !STOCK.equals(stock)) return false;
        try {
            // A catalog still identifying itself as the original build must match it exactly.
            return !at(catalog, start(catalog, 0, "m_BuildResultHash"), current ? BUILD_24210 : BUILD)
                    && (current ? LAYOUT_24210 : LAYOUT).equals(fingerprint(catalog, edits));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    // The surrounding JSON, internal IDs, bucket table, types, offsets and all nonvolatile
    // bytes are pinned. Decode one field at a time instead of building a 65 MB JSON tree.
    static String fingerprint(byte[] catalog, List<CatalogPatch.Edit> edits) {
        MessageDigest digest = CatalogPatch.digest();
        int build = start(catalog, 0, "m_BuildResultHash");
        require(hex32(catalog, build, 1) && catalog[build + 32] == '"');
        digest.update(catalog, 0, build);
        int cursor = build + 32;
        for (String field : new String[]{"m_KeyDataString", "m_EntryDataString", "m_ExtraDataString"}) {
            int begin = start(catalog, cursor, field);
            int end = begin;
            while (end < catalog.length && catalog[end] != '"') end++;
            // The 2.42.10 key table alone contains 25,177,564 encoded bytes.
            require(end < catalog.length && end - begin <= 28_000_000 && (end - begin) % 4 == 0);
            digest.update(catalog, cursor, begin - cursor);
            ByteBuffer decoded = Base64.getDecoder().decode(ByteBuffer.wrap(catalog, begin, end - begin));
            byte[] data = decoded.array();
            require(decoded.arrayOffset() == 0 && data.length == decoded.remaining());
            if (field.equals("m_KeyDataString")) keys(data);
            else if (field.equals("m_EntryDataString")) entries(data, begin, edits);
            else extra(data);
            digest.update(data);
            cursor = end;
        }
        digest.update(catalog, cursor, catalog.length - cursor);
        return CatalogPatch.hex(digest.digest());
    }

    private static void keys(byte[] data) {
        for (int i = 5; i + 32 <= data.length; i++) {
            // A standalone 32-character dependency key or the suffix of a bundle name.
            boolean standalone = data[i-5] == 0 && data[i-4] == 32 && data[i-3] == 0
                    && data[i-2] == 0 && data[i-1] == 0;
            if ((standalone || (data[i-1] == '_' && at(data, i+32, SUFFIX))) && hex32(data, i, 1)) {
                Arrays.fill(data, i, i + 32, (byte) 0);
                i += 31;
            }
        }
    }

    private static void extra(byte[] data) {
        for (int i = 0; i < data.length; i++) {
            if (data[i] != '"') continue;
            if (at(data, i, HASH)) {
                int begin = i + HASH.length;
                require(hex32(data, begin, 2) && data[begin + 64] == '"');
                Arrays.fill(data, begin, begin + 64, (byte) 0);
                i = begin + 63;
            } else if (at(data, i, SIZE)) {
                int begin = i + SIZE.length;
                int end = begin;
                while (end + 1 < data.length && data[end] >= '0' && data[end] <= '9' && data[end+1] == 0)
                    end += 2;
                require(end > begin && end < data.length && data[end] == ',');
                Arrays.fill(data, begin, end, (byte) 0);
                i = end - 1;
            }
        }
    }

    private static void entries(byte[] data, int begin, List<CatalogPatch.Edit> edits) {
        ByteBuffer rows = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        require(data.length >= 4 && data.length == 4L + 28L * rows.getInt(0));
        BitSet protectedKeys = new BitSet();
        for (CatalogPatch.Edit edit : edits) {
            int relative = edit.offset - begin;
            require(relative >= 0 && relative % 4 == 0);
            int pos = relative / 4 * 3;
            int row = 4 + (pos + 2 - 4) / 28 * 28;
            int skip = row - pos;
            require(skip >= 0 && skip <= 2 && row + 20 <= data.length);
            // inspect() has already verified each installed choice. Normalize only the scratch copy.
            byte[] stock = Base64.getDecoder().decode(edit.original);
            require(pos + stock.length <= data.length && stock.length >= skip + 20);
            System.arraycopy(stock, 0, data, pos, stock.length);
            protect(protectedKeys, stock, skip);
            protect(protectedKeys, Base64.getDecoder().decode(edit.swapped), skip);
            if (edit.alternatives != null)
                for (byte[] choice : edit.alternatives) protect(protectedKeys, Base64.getDecoder().decode(choice), skip);
        }
        // The fourth int is the dependency hash. Only unrelated dependency groups may
        // change it, and all rows referencing the same key must still agree.
        int[] hashes = new int[rows.getInt(0)];
        BitSet seen = new BitSet();
        for (int pos = 4; pos < data.length; pos += 28) {
            int key = rows.getInt(pos + 8);
            if (key == -1) continue;
            require(key >= 0 && key < hashes.length);
            int hash = rows.getInt(pos + 12);
            require(!seen.get(key) || hashes[key] == hash);
            seen.set(key);
            hashes[key] = hash;
            if (!protectedKeys.get(key)) rows.putInt(pos + 12, 0);
        }
    }

    private static void protect(BitSet keys, byte[] row, int skip) {
        int key = ByteBuffer.wrap(row).order(ByteOrder.LITTLE_ENDIAN).getInt(skip + 8);
        if (key >= 0) keys.set(key);
    }

    private static boolean hex32(byte[] data, int pos, int stride) {
        if (pos + 32 * stride >= data.length) return false;
        for (int n = 0; n < 32; n++, pos += stride) {
            int c = data[pos];
            if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) return false;
            if (stride == 2 && data[pos+1] != 0) return false;
        }
        return true;
    }

    private static int start(byte[] data, int from, String field) {
        byte[] key = ("\"" + field + "\":\"").getBytes(StandardCharsets.US_ASCII);
        for (int i = from; i <= data.length - key.length; i++)
            if (data[i] == '"' && at(data, i, key)) return i + key.length;
        throw new IllegalArgumentException();
    }

    private static boolean at(byte[] data, int from, byte[] key) {
        if (from + key.length > data.length) return false;
        for (int i = 0; i < key.length; i++) if (data[from+i] != key[i]) return false;
        return true;
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException();
    }
}
