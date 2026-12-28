package com.restocampus.util;

import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** ISO QR version 2-L, byte mode, mask 0. The payload is always 32 ASCII characters.
 * One block of 34 data and 10 Reed-Solomon check bytes, plus seven remainder bits.
 */
public final class TicketQr {
    private static final int SIZE = 25;
    private final boolean[][] dark = new boolean[SIZE][SIZE];
    private final boolean[][] function = new boolean[SIZE][SIZE];

    private TicketQr(String code) {
        if (!code.matches("[A-Za-z0-9_-]{32}")) throw new IllegalArgumentException("Invalid ticket payload");
        for (int i = 0; i < SIZE; i++) {
            set(i, 6, i % 2 == 0);
            set(6, i, i % 2 == 0);
        }
        square(3, 3, 4);
        square(21, 3, 4);
        square(3, 21, 4);
        square(18, 18, 2);
        format();
        int[] bytes = encode(code);
        int bit = 0;
        for (int right = SIZE - 1; right > 0; right -= 2) {
            if (right == 6) right--;
            for (int row = 0; row < SIZE; row++) {
                int pair = right < 6 ? right + 1 : right;
                int y = (pair & 2) == 0 ? SIZE - 1 - row : row;
                for (int x = right; x >= right - 1; x--) {
                    if (function[y][x]) continue;
                    boolean data = bit < bytes.length * 8 && ((bytes[bit/8] >> (7 - bit%8)) & 1) != 0;
                    dark[y][x] = data ^ ((x + y) % 2 == 0);
                    bit++;
                }
            }
        }
        if (bit != 359) throw new IllegalStateException("QR layout");
    }

    private void set(int x, int y, boolean value) {
        if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
        function[y][x] = true;
        dark[y][x] = value;
    }

    private void square(int x, int y, int radius) {
        for (int i = -radius; i <= radius; i++) for (int j = -radius; j <= radius; j++) {
            int distance = Math.max(Math.abs(i), Math.abs(j));
            set(x+i, y+j, radius == 4 ? distance != 2 && distance != 4 : distance != 1);
        }
    }

    private void format() {
        for (int i = 0; i < 15; i++) {
            boolean b = (0x77c4 & (1 << i)) != 0;
            if (i <= 7) set(8, i < 6 ? i : i+1, b);
            else set(i == 8 ? 7 : 14-i, 8, b);
            if (i < 8) set(SIZE-1-i, 8, b);
            else set(8, SIZE-15+i, b);
        }
        set(8, SIZE-8, true);
    }

    private static int[] encode(String code) {
        int[] bytes = new int[44];
        bytes[0] = 0x42; // 0100 (byte), high four bits of length 32
        for (int i = 0; i < 32; i++) {
            bytes[i+1] |= code.charAt(i) >>> 4;
            bytes[i+2] = (code.charAt(i) & 15) << 4;
        }
        int[] divisor = {216,194,159,111,199,94,95,113,157,193};
        for (int i = 0; i < 34; i++) {
            int factor = bytes[i] ^ bytes[34];
            for (int j = 0; j < 10; j++) {
                int product = 0;
                for (int bit = 7; bit >= 0; bit--) {
                    product = (product << 1) ^ ((product & 128) != 0 ? 0x11d : 0);
                    if ((factor & (1 << bit)) != 0) product ^= divisor[j];
                }
                bytes[34+j] = product ^ (j == 9 ? 0 : bytes[35+j]);
            }
        }
        return bytes;
    }

    public static byte[] png(String code) {
        var qr = new TicketQr(code);
        int side = (SIZE + 8) * 12;
        var image = new BufferedImage(side, side, BufferedImage.TYPE_BYTE_BINARY);
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
            int i = x/12-4, j = y/12-4;
            boolean black = i >= 0 && i < SIZE && j >= 0 && j < SIZE && qr.dark[j][i];
            image.setRGB(x, y, black ? 0 : 0xffffff);
        }
        try (var out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
