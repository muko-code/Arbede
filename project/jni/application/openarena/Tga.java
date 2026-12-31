package com.mukocode.arbede;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** True-colour TGA with optional run-length encoding, sampled during decoding. */
final class Tga {
    final int width, height;
    final int[] pixels;

    Tga(InputStream source) throws IOException {
        DataInputStream in = new DataInputStream(source);
        byte[] header = new byte[18];
        in.readFully(header);
        int w = (header[12] & 255) | ((header[13] & 255) << 8);
        int h = (header[14] & 255) | ((header[15] & 255) << 8);
        boolean rle = header[2] == 10;
        if (header[1] != 0 || (!rle && header[2] != 2) || (header[16] != 24 && header[16] != 32)
                || w == 0 || h == 0 || w > 4096 || h > 4096) throw new IOException();
        in.readFully(new byte[header[0] & 255]);
        int step = (Math.max(w, h) + 383) / 384;
        width = (w + step - 1) / step;
        height = (h + step - 1) / step;
        pixels = new int[width * height];
        int remaining = 0, pixel = 0;
        boolean repeat = false;
        for (int y = 0; y < h; y++) {
            if (Thread.currentThread().isInterrupted()) throw new IOException();
            int row = (header[17] & 32) == 0 ? h - 1 - y : y;
            for (int x = 0; x < w; x++) {
                boolean read = !repeat;
                if (rle && remaining == 0) {
                    int packet = in.readUnsignedByte();
                    repeat = (packet & 128) != 0;
                    remaining = (packet & 127) + 1;
                    read = true;
                }
                if (rle) remaining--;
                if (read) {
                    int b = in.readUnsignedByte(), g = in.readUnsignedByte(), r = in.readUnsignedByte();
                    if (header[16] == 32) in.readUnsignedByte();
                    pixel = 0xff000000 | (r << 16) | (g << 8) | b;
                }
                int col = (header[17] & 16) == 0 ? x : w - 1 - x;
                if (row % step == 0 && col % step == 0) pixels[row / step * width + col / step] = pixel;
            }
        }
    }
}
