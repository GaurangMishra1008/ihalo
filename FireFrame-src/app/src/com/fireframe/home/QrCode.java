package com.fireframe.home;

import java.nio.charset.StandardCharsets;

/**
 * FireFrame Custom: a tiny QR code maker for the "Use mobile as remote" bubble, so a phone camera can open
 * the remote. Only what that needs: byte mode, error correction level L, versions 1 to 5 (up to 106 bytes,
 * one Reed-Solomon block each), with the best of the 8 masks. Plain Java, no Android classes.
 * Follows the QR spec (ISO/IEC 18004) the same way as Project Nayuki's MIT-licensed generator.
 */
final class QrCode {
    // Level L, versions 1..5: data codewords and error correction codewords (one block).
    private static final int[] DATA = {0, 19, 34, 55, 80, 108};
    private static final int[] ECC = {0, 7, 10, 15, 20, 26};
    private static final int[] ALIGN = {0, 0, 18, 22, 26, 30}; // the one alignment pattern's centre (v2..5)

    final int size;
    private final boolean[][] dark, function;

    private QrCode(int version) {
        size = version * 4 + 17;
        dark = new boolean[size][size];
        function = new boolean[size][size];
    }

    /** True where the module at column x, row y is dark. */
    boolean get(int x, int y) { return dark[y][x]; }

    /** The code for this text, or null if it is longer than 106 bytes. */
    static QrCode encode(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        int version = 1;
        while (version <= 5 && 4 + 8 + bytes.length * 8 > DATA[version] * 8) version++;
        if (version > 5) return null;
        QrCode q = new QrCode(version);
        byte[] data = q.dataCodewords(bytes, DATA[version]);
        byte[] ecc = remainder(data, divisor(ECC[version]));
        byte[] all = new byte[data.length + ecc.length];
        System.arraycopy(data, 0, all, 0, data.length);
        System.arraycopy(ecc, 0, all, data.length, ecc.length);
        q.functionPatterns(version);
        q.placeCodewords(all);
        int best = 0;
        long bestScore = Long.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            q.applyMask(m);
            q.formatBits(m);
            long score = q.penalty();
            if (score < bestScore) { best = m; bestScore = score; }
            q.applyMask(m); // XOR again: undone
        }
        q.applyMask(best);
        q.formatBits(best);
        return q;
    }

    // Mode 0100 (bytes), an 8-bit length, the bytes, a terminator, then the 0xEC 0x11 padding.
    private byte[] dataCodewords(byte[] bytes, int capacity) {
        byte[] out = new byte[capacity];
        int[] pos = {0};
        put(out, pos, 0b0100, 4);
        put(out, pos, bytes.length, 8);
        for (byte b : bytes) put(out, pos, b & 0xFF, 8);
        put(out, pos, 0, Math.min(4, capacity * 8 - pos[0]));
        pos[0] = (pos[0] + 7) / 8 * 8;
        for (int i = pos[0] / 8, pad = 0xEC; i < capacity; i++, pad ^= 0xEC ^ 0x11) out[i] = (byte) pad;
        return out;
    }

    private static void put(byte[] out, int[] pos, int value, int bits) {
        for (int i = bits - 1; i >= 0; i--, pos[0]++) {
            if (((value >>> i) & 1) != 0) out[pos[0] >>> 3] |= (byte) (0x80 >>> (pos[0] & 7));
        }
    }

    private void set(int x, int y, boolean isDark) {
        dark[y][x] = isDark;
        function[y][x] = true;
    }

    private void functionPatterns(int version) {
        for (int i = 0; i < size; i++) { // timing lines
            set(6, i, i % 2 == 0);
            set(i, 6, i % 2 == 0);
        }
        finder(3, 3);
        finder(size - 4, 3);
        finder(3, size - 4);
        if (version >= 2) {
            int c = ALIGN[version];
            for (int dy = -2; dy <= 2; dy++)
                for (int dx = -2; dx <= 2; dx++) set(c + dx, c + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
        }
        formatBits(0); // reserves the format areas; written for real once the mask is picked
    }

    // A 7x7 finder with its light border, clipped at the edges.
    private void finder(int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int x = cx + dx, y = cy + dy, d = Math.max(Math.abs(dx), Math.abs(dy));
                if (x >= 0 && x < size && y >= 0 && y < size) set(x, y, d != 2 && d != 4);
            }
        }
    }

    // Level L (01) and the mask, BCH-protected, in both copies; plus the always-dark module.
    private void formatBits(int mask) {
        int data = 1 << 3 | mask, rem = data;
        for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        int bits = (data << 10 | rem) ^ 0x5412;
        for (int i = 0; i <= 5; i++) set(8, i, bit(bits, i));
        set(8, 7, bit(bits, 6));
        set(8, 8, bit(bits, 7));
        set(7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) set(14 - i, 8, bit(bits, i));
        for (int i = 0; i < 8; i++) set(size - 1 - i, 8, bit(bits, i));
        for (int i = 8; i < 15; i++) set(8, size - 15 + i, bit(bits, i));
        set(8, size - 8, true);
    }

    private static boolean bit(int x, int i) { return ((x >>> i) & 1) != 0; }

    // The zigzag: two columns at a time from the bottom right, up then down, skipping the timing column.
    private void placeCodewords(byte[] data) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!function[y][x] && i < data.length * 8) {
                        dark[y][x] = bit(data[i >>> 3], 7 - (i & 7));
                        i++;
                    }
                }
            }
        }
    }

    private void applyMask(int m) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (function[y][x]) continue;
                boolean flip;
                switch (m) {
                    case 0: flip = (x + y) % 2 == 0; break;
                    case 1: flip = y % 2 == 0; break;
                    case 2: flip = x % 3 == 0; break;
                    case 3: flip = (x + y) % 3 == 0; break;
                    case 4: flip = (x / 3 + y / 2) % 2 == 0; break;
                    case 5: flip = x * y % 2 + x * y % 3 == 0; break;
                    case 6: flip = (x * y % 2 + x * y % 3) % 2 == 0; break;
                    default: flip = ((x + y) % 2 + x * y % 3) % 2 == 0; break;
                }
                if (flip) dark[y][x] = !dark[y][x];
            }
        }
    }

    // The spec's four penalty rules: runs, 2x2 blocks, finder look-alikes, and the dark/light balance.
    private long penalty() {
        long p = 0;
        int darkCount = 0;
        for (int a = 0; a < size; a++) {
            for (int pass = 0; pass < 2; pass++) { // rows, then columns
                int run = 1;
                for (int b = 1; b <= size; b++) {
                    boolean same = b < size && cell(pass, a, b) == cell(pass, a, b - 1);
                    if (same) { run++; continue; }
                    if (run >= 5) p += 3 + (run - 5);
                    run = 1;
                }
                for (int b = 0; b + 11 <= size; b++) {
                    if (finderLike(pass, a, b, true) || finderLike(pass, a, b, false)) p += 40;
                }
            }
        }
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (dark[y][x]) darkCount++;
                if (x + 1 < size && y + 1 < size && dark[y][x] == dark[y][x + 1] && dark[y][x] == dark[y + 1][x]
                        && dark[y][x] == dark[y + 1][x + 1]) p += 3;
            }
        }
        int total = size * size;
        int k = (Math.abs(darkCount * 20 - total * 10) + total - 1) / total - 1;
        return p + Math.max(0, k) * 10L;
    }

    private boolean cell(int pass, int a, int b) { return pass == 0 ? dark[a][b] : dark[b][a]; }

    // 1011101 with four light modules on one side.
    private boolean finderLike(int pass, int a, int b, boolean lightFirst) {
        final int[] pattern = lightFirst ? new int[] {0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1} : new int[] {1, 0, 1, 1, 1, 0, 1, 0, 0, 0, 0};
        for (int i = 0; i < 11; i++) if (cell(pass, a, b + i) != (pattern[i] == 1)) return false;
        return true;
    }

    // ---- Reed-Solomon over GF(256), polynomial 0x11D ----

    private static byte[] divisor(int degree) {
        byte[] r = new byte[degree];
        r[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                r[j] = (byte) mul(r[j] & 0xFF, root);
                if (j + 1 < degree) r[j] ^= r[j + 1];
            }
            root = mul(root, 0x02);
        }
        return r;
    }

    private static byte[] remainder(byte[] data, byte[] div) {
        byte[] r = new byte[div.length];
        for (byte b : data) {
            int factor = (b ^ r[0]) & 0xFF;
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) r[i] ^= (byte) mul(div[i] & 0xFF, factor);
        }
        return r;
    }

    private static int mul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }
}
