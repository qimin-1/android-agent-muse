package com.linyuan.app;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * Edge-TTS 的 v2 Sec-MS-GEC 签名（魔改 SHA-256 + 自定义 CS64 摘要）。
 *
 * <p>逐行移植自 rany2/edge-tts 的 src/edge_tts/drm.py（2026-10 核对）。
 * 一个常量错就 403。固定时间戳的参考答案（Python 跑出，作为对拍预言机）：
 * <ul>
 *   <li>1730000000 → 50065ABF67B90F95-49BDAF24D28ECEB38DAEEC84DEAA71E91F92945EA8A47921C58FB4F8F79A4F5E</li>
 *   <li>1700000000 → 2CD23A2CA0B2595A-F3C846C370E05F9CC83ACC5F995C5F5D87A4D0F14CE8936A0F902E64099E38A2</li>
 *   <li>1609459200 → 0548AAA9D28D83D6-BAAD4C2ADC7C1D94CBB1809DFE512562E2430B3B3C8F49C25D48F790646565AA</li>
 *   <li>1000000000 → 5E9153719FADA922-14D2A75113EC5862E17303287DCDB197E3A671DF9FCC53C100D6B27928384B98</li>
 * </ul>
 */
final class EdgeTtsDrm {

    private static final String TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4";
    private static final long WIN_EPOCH = 11644473600L;
    private static final long MASK = 0xFFFFFFFFL;

    private static final long[] SHA256_INITIAL = {
            0x6A09E667L, 0xBB67AE85L, 0x3C6EF372L, 0xA54FF53AL,
            0x510E527FL, 0x9B05688CL, 0x1F83D9ABL, 0x5BE0CD19L
    };
    private static final long[] SHA256_STATE = {
            0xFD9FBEA2L, 0x91243CE7L, 0xBE499094L, 0xCD2E1E0AL,
            0x6C006F49L, 0x04BD35ABL, 0xFEB0A7E4L, 0x03EFFBD2L
    };
    private static final long[] SHA256_SCHEDULE = {
            0xEB24BF9EL, 0x1558691FL, 0xA0C09EE2L, 0x0CFA32BAL,
            0xA622EE8CL, 0xD1DD9491L, 0xC0DD25A0L, 0xF9E70AB6L,
            0xF0C31573L, 0x7058CE4EL, 0x7188E606L, 0x00E5AB33L,
            0xD258B060L, 0x72766564L
    };
    private static final long[] SHA256_ROUND_CONSTANTS = {
            0x428A2F98L, 0x71374491L, 0xB5C0FBCFL, 0xE9B5DBA5L,
            0x3956C25BL, 0x59F111F1L, 0x923F82A4L, 0xAB1C5ED5L,
            0xD807AA98L, 0x12835B01L, 0x243185BEL, 0x550C7DC3L,
            0x72BE5D74L, 0x80DEB1FEL, 0x9BDC06A7L, 0xC19BF174L,
            0xE49B69C1L, 0xEFBE4786L, 0x0FC19DC6L, 0x240CA1CCL,
            0x2DE92C6FL, 0x4A7484AAL, 0x5CB0A9DCL, 0x76F988DAL,
            0x983E5152L, 0xA831C66DL, 0xB00327C8L, 0xBF597FC7L,
            0xC6E00BF3L, 0xD5A79147L, 0x06CA6351L, 0x14292967L,
            0x27B70A85L, 0x2E1B2138L, 0x4D2C6DFCL, 0x53380D13L,
            0x650A7354L, 0x766A0ABBL, 0x81C2C92EL, 0x92722C85L,
            0xA2BFE8A1L, 0xA81A664BL, 0xC24B8B70L, 0xC76C51A3L,
            0xD192E819L, 0xD6990624L, 0xF40E3585L, 0x106AA070L,
            0x19A4C116L, 0x1E376C08L, 0x2748774CL, 0x34B0BCB5L,
            0x391C0CB3L, 0x4ED8AA4AL, 0x5B9CCA4FL, 0x682E6FF3L,
            0x748F82EEL, 0x78A5636FL, 0x84C87814L, 0x8CC70208L,
            0x90BEFFFAL, 0xA4506CEBL, 0xBEF9A3F7L, 0xC67178F2L
    };
    private static final long SHA256_ADJUSTMENT = 0xC9DC06A7L;
    private static final long SIGMA0_ADJUSTMENT = 0x059C0B80L;
    private static final long SIGMA1_ADJUSTMENT = 0x000B92C0L;

    private static final long[] SHA256_BLOCK_CONSTANTS = buildBlockConstants();

    private static long[] buildBlockConstants() {
        long[] r = new long[64];
        for (int i = 0; i < 14; i++) r[i] = SHA256_ROUND_CONSTANTS[i];
        r[14] = SHA256_ADJUSTMENT;
        for (int i = 15; i < 64; i++) r[i] = SHA256_ROUND_CONSTANTS[i];
        return r;
    }

    private static final long[][] CS64_COEFFICIENTS = {
            {0xE82E91B1L, 0xB32700D0L}, {0x44DE24C6L, 0x88DFF51DL},
            {0x3BEB65BCL, 0x29514038L}, {0xC89C5933L, 0xB328CBDFL},
            {0x8D1EC211L, 0xD405B4D5L}, {0x314EF5D5L, 0x26E55F3CL},
            {0xE92491B1L, 0x607801C6L}, {0xF0A5B9D5L, 0x82B2C1FBL},
            {0x06064CF3L, 0xFA51A3DAL}, {0xDA79FA60L, 0x207CC464L},
            {0xBED20560L, 0x3C3C74F3L}, {0x89F9C9F8L, 0xD2D14B61L},
            {0x35FA38C6L, 0xBB04A2C1L}, {0xCB49E3C6L, 0xC5626167L}
    };
    private static final long CS64_FACTOR = 0x82893933L;
    private static final long CS64_ADJUSTMENT0 = 0xF2F90B1AL;
    private static final long CS64_ADJUSTMENT1 = 0x0B1A0000L;

    private EdgeTtsDrm() { }

    private static long rol16(long value) {
        value &= MASK;
        return ((value << 16) | (value >>> 16)) & MASK;
    }

    private static long sigma0(long value) {
        return ((value >> 7) ^ (value << 25) ^ (value >> 18) ^ (value << 14) ^ (value >> 3)) & MASK;
    }

    private static long sigma1(long value) {
        return ((value >> 17) ^ (value << 15) ^ (value >> 19) ^ (value << 13) ^ (value >> 10)) & MASK;
    }

    /** LE uint32 列表，零填充到偶数个。 */
    private static long[] wordsLe4Even(byte[] data) {
        int pad = (-data.length) % 4;
        if (pad < 0) pad += 4;
        byte[] padded = new byte[data.length + pad];
        System.arraycopy(data, 0, padded, 0, data.length);
        if (padded.length == 0) return new long[0];
        int n = padded.length / 4;
        long[] words = new long[n];
        ByteBuffer bb = ByteBuffer.wrap(padded).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < n; i++) words[i] = bb.getInt() & MASK;
        if (words.length % 2 != 0) {
            long[] r = new long[words.length + 1];
            System.arraycopy(words, 0, r, 0, words.length);
            return r;
        }
        return words;
    }

    private static long[] sha256Rounds(long[] state, long[] words, int firstRound) {
        long a = state[0], b = state[1], c = state[2], d = state[3];
        long e = state[4], f = state[5], g = state[6], h = state[7];
        long[] constants = (firstRound == 14) ? SHA256_BLOCK_CONSTANTS : SHA256_ROUND_CONSTANTS;
        int aligned = (int) Math.min(64, ((firstRound + 7) / 8) * 8);
        // 前导 0..7 轮：每轮一次普通 round（元组赋值）
        for (int index = firstRound; index < aligned; index++) {
            long rotE = e * 0x100000001L;
            long rotA = a * 0x100000001L;
            long t1 = h + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (g ^ (e & (f ^ g))) + constants[index] + words[index];
            long t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22))
                    + ((a & b) | (c & (a | b)));
            long oA = a, oB = b, oC = c, oD = d, oE = e, oF = f, oG = g;
            a = (t1 + t2) & MASK;
            b = oA;
            c = oB;
            d = oC;
            e = (oD + t1) & MASK;
            f = oE;
            g = oF;
            h = oG;
        }
        // 8 轮一组的展开（每组的 rot_e/rot_a 取自当前 e/a）
        for (int index = aligned; index < 64; index += 8) {
            long rotE, rotA, t1, t2;
            // sub-round 0：rotE=e, rotA=a
            rotE = e * 0x100000001L; rotA = a * 0x100000001L;
            t1 = h + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (g ^ (e & (f ^ g))) + constants[index] + words[index];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((a & b) | (c & (a | b)));
            d = (d + t1) & MASK;
            h = (t1 + t2) & MASK;
            // sub-round 1：rotE=d, rotA=h
            rotE = d * 0x100000001L; rotA = h * 0x100000001L;
            t1 = g + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (f ^ (d & (e ^ f))) + constants[index + 1] + words[index + 1];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((h & a) | (b & (h | a)));
            c = (c + t1) & MASK;
            g = (t1 + t2) & MASK;
            // sub-round 2：rotE=c, rotA=g
            rotE = c * 0x100000001L; rotA = g * 0x100000001L;
            t1 = f + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (e ^ (c & (d ^ e))) + constants[index + 2] + words[index + 2];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((g & h) | (a & (g | h)));
            b = (b + t1) & MASK;
            f = (t1 + t2) & MASK;
            // sub-round 3：rotE=b, rotA=f
            rotE = b * 0x100000001L; rotA = f * 0x100000001L;
            t1 = e + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (d ^ (b & (c ^ d))) + constants[index + 3] + words[index + 3];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((f & g) | (h & (f | g)));
            a = (a + t1) & MASK;
            e = (t1 + t2) & MASK;
            // sub-round 4：rotE=a, rotA=e
            rotE = a * 0x100000001L; rotA = e * 0x100000001L;
            t1 = d + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (c ^ (a & (b ^ c))) + constants[index + 4] + words[index + 4];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((e & f) | (g & (e | f)));
            h = (h + t1) & MASK;
            d = (t1 + t2) & MASK;
            // sub-round 5：rotE=h, rotA=d
            rotE = h * 0x100000001L; rotA = d * 0x100000001L;
            t1 = c + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (b ^ (h & (a ^ b))) + constants[index + 5] + words[index + 5];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((d & e) | (f & (d | e)));
            g = (g + t1) & MASK;
            c = (t1 + t2) & MASK;
            // sub-round 6：rotE=g, rotA=c
            rotE = g * 0x100000001L; rotA = c * 0x100000001L;
            t1 = b + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (a ^ (g & (h ^ a))) + constants[index + 6] + words[index + 6];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((c & d) | (e & (c | d)));
            f = (f + t1) & MASK;
            b = (t1 + t2) & MASK;
            // sub-round 7：rotE=f, rotA=b
            rotE = f * 0x100000001L; rotA = b * 0x100000001L;
            t1 = a + ((rotE >>> 6) ^ (rotE >>> 11) ^ (rotE >>> 25))
                    + (h ^ (f & (g ^ h))) + constants[index + 7] + words[index + 7];
            t2 = ((rotA >>> 2) ^ (rotA >>> 13) ^ (rotA >>> 22)) + ((b & c) | (d & (b | c)));
            e = (e + t1) & MASK;
            a = (t1 + t2) & MASK;
        }
        return new long[]{a, b, c, d, e, f, g, h};
    }

    private static void expandSchedule(long[] words, int firstWord) {
        for (int index = firstWord; index < 64; index++) {
            long x = words[index - 2];
            long y = words[index - 15];
            long sigma1 = (x >> 17) ^ (x << 15) ^ (x >> 19) ^ (x << 13) ^ (x >> 10);
            long sigma0 = (y >> 7) ^ (y << 25) ^ (y >> 18) ^ (y << 14) ^ (y >> 3);
            words[index] = (sigma1 + words[index - 7] + sigma0 + words[index - 16]) & MASK;
        }
    }

    private static long[] sha256Init(byte[] data) {
        long[] words = new long[64];
        words[14] = ((long) (data[0] & 0xFF) << 16) | ((data[1] & 0xFF) << 8) | (data[2] & 0xFF);
        words[15] = ((long) (data[3] & 0xFF) << 24) | ((data[4] & 0xFF) << 16)
                | ((data[5] & 0xFF) << 8) | (data[6] & 0xFF);
        for (int index = 16; index < 30; index++) {
            long value = SHA256_SCHEDULE[index - 16];
            value += (index == 16)
                    ? (sigma1(words[index - 2]) ^ SIGMA1_ADJUSTMENT)
                    : sigma1(words[index - 2]);
            if (index - 7 >= 14) value += words[index - 7];
            if (index - 15 >= 14) {
                value += (index == 29)
                        ? (sigma0(words[index - 15]) ^ SIGMA0_ADJUSTMENT)
                        : sigma0(words[index - 15]);
            }
            words[index] = value & MASK;
        }
        words[30] = (sigma1(words[28]) + words[23] + sigma0(words[15]) + words[14]
                + SHA256_ADJUSTMENT - SHA256_ROUND_CONSTANTS[14]) & MASK;
        expandSchedule(words, 31);
        long[] working = sha256Rounds(SHA256_STATE, words, 14);
        long[] result = new long[8];
        for (int i = 0; i < 8; i++) result[i] = (SHA256_INITIAL[i] + working[i]) & MASK;
        return result;
    }

    private static byte[] sha256Digest(byte[] data) {
        if (data.length < 7) throw new IllegalArgumentException("Token salt must contain at least seven bytes");
        int length = 57 + data.length;
        int nZeros = Math.floorMod(55 - length, 64);
        byte[] tail = new byte[data.length - 7 + 1 + nZeros + 8];
        int p = 0;
        for (int i = 7; i < data.length; i++) tail[p++] = data[i];
        tail[p++] = (byte) 0x80;
        p += nZeros;
        long bitLen = (long) length * 8;
        for (int i = 7; i >= 0; i--) tail[p++] = (byte) ((bitLen >>> (i * 8)) & 0xFF);

        long[] state = sha256Init(data);
        for (int off = 0; off < tail.length; off += 64) {
            long[] words = new long[64];
            ByteBuffer bb = ByteBuffer.wrap(tail, off, 64).order(ByteOrder.BIG_ENDIAN);
            for (int i = 0; i < 16; i++) words[i] = bb.getInt() & MASK;
            expandSchedule(words, 16);
            long[] working = sha256Rounds(state, words, 0);
            for (int i = 0; i < 8; i++) state[i] = (state[i] + working[i]) & MASK;
        }
        ByteBuffer out = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN);
        for (int i = 0; i < 8; i++) out.putInt((int) state[i]);
        return out.array();
    }

    private static long[] cs64Digest(byte[] data, byte[] digest) {
        long keyA = (digest[0] & 0xFF) | ((digest[1] & 0xFF) << 8)
                | ((digest[2] & 0xFF) << 16) | ((digest[3] & 0xFFL) << 24);
        long keyB = (digest[4] & 0xFF) | ((digest[5] & 0xFF) << 8)
                | ((digest[6] & 0xFF) << 16) | ((digest[7] & 0xFFL) << 24);
        keyA |= 1;
        keyB |= 1;
        long fA = (keyA * CS64_FACTOR) & MASK;
        long fB = (keyB * CS64_FACTOR) & MASK;
        long[] factors = {fA, fB};

        List<Long> terms = new ArrayList<Long>();
        List<Long> offsets = new ArrayList<Long>();
        for (int i = 0; i < CS64_COEFFICIENTS.length; i++) {
            terms.add((CS64_COEFFICIENTS[i][0] * factors[i % 2]) & MASK);
            offsets.add(CS64_COEFFICIENTS[i][1]);
        }
        byte[] prefixed = new byte[data.length + 1];
        prefixed[0] = 0;
        System.arraycopy(data, 0, prefixed, 1, data.length);
        long[] w = wordsLe4Even(prefixed);
        for (int index = 0; index < w.length; index++) {
            long word = w[index];
            long term = word * ((index % 2 == 0) ? keyA : keyB);
            long offset = rol16(word) * ((index % 2 == 0) ? 0xEF0569FBL : 0xC31713DBL);
            if (index == 0) {
                term += CS64_ADJUSTMENT0 * factors[0];
                offset += CS64_ADJUSTMENT1;
            }
            terms.add(term & MASK);
            offsets.add(offset & MASK);
        }
        long swapAcc = 0, swapLast = 0, state = 0, acc = 0;
        for (int index = 0; index < terms.size(); index += 2) {
            long x = terms.get(index), y = terms.get(index + 1);
            long t = rol16((offsets.get(index) + x) & MASK);
            long q = (t * 0x76F50F34L) & MASK;
            swapAcc += (rol16(q) * 0xC3EFEA97L + q) & MASK;
            t = rol16((offsets.get(index + 1) + y) & MASK);
            q = (t * 0x1881CE3CL) & MASK;
            swapLast = (rol16(q) * 0x35BD1EC9L + q) & MASK;
            swapAcc = (swapAcc + swapLast) & MASK;

            state = (state * keyA + x) & MASK;
            state = (rol16(state) * 0xCF98B111L) & MASK;
            state = (rol16(state) * 0x87085B9FL) & MASK;
            state = (rol16(state) * 0x12CEB96DL) & MASK;
            state = (rol16(state) * 0x257E1D83L) & MASK;
            acc += state;
            t = (state * keyB + y) & MASK;
            t = (rol16(t) * 0xA27416F5L) & MASK;
            t = (rol16(t) * 0xD38396FFL) & MASK;
            state = (rol16((rol16(t) * 0x7C932B89L) & MASK) * 0xBFA49F69L) & MASK;
            acc = (acc + state) & MASK;
        }
        return new long[]{swapLast ^ state, swapAcc ^ acc};
    }

    private static String[] tokenHash(byte[] data) {
        byte[] digest = sha256Digest(data);
        long[] cs = cs64Digest(data, digest);
        ByteBuffer cb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        cb.putInt((int) cs[0]); cb.putInt((int) cs[1]);
        String cs64 = hex(cb.array()).toUpperCase();
        String sha = hex(digest).toUpperCase();
        return new String[]{cs64, sha};
    }

    public static String generateSecMsGecV2(long unixTimestamp) {
        long ticks = unixTimestamp;
        ticks += WIN_EPOCH;
        ticks -= ticks % 300;
        ticks *= 10000000L; // S_TO_NS/100 = 1e7
        String strToHash = ticks + TRUSTED_CLIENT_TOKEN;
        String[] th = tokenHash(strToHash.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return th[0] + "-" + th[1];
    }

    public static String generateSecMsGecV2() {
        return generateSecMsGecV2(System.currentTimeMillis() / 1000L);
    }

    private static String hex(byte[] b) {
        char[] H = "0123456789abcdef".toCharArray();
        char[] out = new char[b.length * 2];
        for (int i = 0; i < b.length; i++) {
            int v = b[i] & 0xFF;
            out[i * 2] = H[v >>> 4];
            out[i * 2 + 1] = H[v & 0xF];
        }
        return new String(out);
    }

    public static void main(String[] args) {
        long[] tests = {1730000000L, 1700000000L, 1609459200L, 1000000000L};
        for (long ts : tests) {
            System.out.println(ts + " -> " + generateSecMsGecV2(ts));
        }
    }
}
