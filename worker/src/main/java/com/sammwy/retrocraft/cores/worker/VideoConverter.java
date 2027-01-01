package com.sammwy.retrocraft.cores.worker;

import com.sammwy.retrocraft.cores.stream.FrameCodec;
import com.sun.jna.Pointer;

/** Reuses native scanline buffers; each conversion returns an immutable-by-convention RGB frame. */
final class VideoConverter {
    private int[] row32 = new int[0];
    private short[] row16 = new short[0];

    FrameCodec.Frame convert(
            Pointer pixels,
            int width,
            int height,
            long pitchBytes,
            int pixelFormat,
            double aspectRatio) {
        if (width < 1 || height < 1 || width > 4096 || height > 4096)
            throw new IllegalStateException("Unsupported video geometry");
        int bpp = pixelFormat == 1 ? 4 : 2;
        if (pitchBytes < (long) width * bpp || pitchBytes > 32768)
            throw new IllegalStateException("Invalid video pitch");
        double scale =
                Math.min(
                        1,
                        Math.min(
                                (double) FrameCodec.MAX_WIDTH / width,
                                (double) FrameCodec.MAX_HEIGHT / height));
        int[] size =
                displaySize(
                        Math.max(1, (int) Math.floor(width * scale)),
                        Math.max(1, (int) Math.floor(height * scale)),
                        aspectRatio);
        int outputWidth = size[0], outputHeight = size[1];
        byte[] rgb = new byte[outputWidth * outputHeight * 3];
        if (bpp == 4 && row32.length < width) row32 = new int[width];
        if (bpp == 2 && row16.length < width) row16 = new short[width];
        int[] sums = new int[outputWidth * 3];
        for (int y = 0; y < outputHeight; y++) {
            java.util.Arrays.fill(sums, 0);
            int y0 = (int) ((long) y * height / outputHeight);
            int y1 = Math.max(y0 + 1, (int) ((long) (y + 1) * height / outputHeight));
            if (bpp == 4) {
                for (int sy = y0; sy < y1; sy++) {
                    pixels.read((long) sy * pitchBytes, row32, 0, width);
                    accumulateRow(row32, null, width, outputWidth, pixelFormat, sums);
                }
            } else {
                for (int sy = y0; sy < y1; sy++) {
                    pixels.read((long) sy * pitchBytes, row16, 0, width);
                    accumulateRow(null, row16, width, outputWidth, pixelFormat, sums);
                }
            }
            int rows = y1 - y0;
            for (int x = 0; x < outputWidth; x++) {
                int x0 = (int) ((long) x * width / outputWidth);
                int x1 = Math.max(x0 + 1, (int) ((long) (x + 1) * width / outputWidth));
                int count = rows * (x1 - x0), target = (y * outputWidth + x) * 3;
                rgb[target] = (byte) (sums[x * 3] / count);
                rgb[target + 1] = (byte) (sums[x * 3 + 1] / count);
                rgb[target + 2] = (byte) (sums[x * 3 + 2] / count);
            }
        }
        return new FrameCodec.Frame(outputWidth, outputHeight, rgb);
    }

    private static void accumulateRow(
            int[] row32, short[] row16, int sourceWidth, int outputWidth, int pixelFormat, int[] sums) {
        int bpp = row32 != null ? 4 : 2;
        for (int x = 0; x < outputWidth; x++) {
            int x0 = (int) ((long) x * sourceWidth / outputWidth);
            int x1 = Math.max(x0 + 1, (int) ((long) (x + 1) * sourceWidth / outputWidth));
            for (int sx = x0; sx < x1; sx++) {
                int p = bpp == 4 ? row32[sx] : Short.toUnsignedInt(row16[sx]);
                int r, g, b;
                if (pixelFormat == 1) {
                    r = (p >>> 16) & 255; g = (p >>> 8) & 255; b = p & 255;
                } else {
                    int greenBits = pixelFormat == 2 ? 6 : 5;
                    r = ((p >>> (greenBits + 5)) & 31) * 255 / 31;
                    g = ((p >>> 5) & ((1 << greenBits) - 1)) * 255 / ((1 << greenBits) - 1);
                    b = (p & 31) * 255 / 31;
                }
                sums[x * 3] += r; sums[x * 3 + 1] += g; sums[x * 3 + 2] += b;
            }
        }
    }

    // Cores report the intended display aspect in av_info; resample the whole frame so
    // surfaces never stretch it (e.g. N64 VI output vs its real 4:3 signal).
    static int[] displaySize(int width, int height, double aspectRatio) {
        if (aspectRatio > 0 && Math.abs((double) width / height / aspectRatio - 1) > 0.02) {
            if ((double) width / height > aspectRatio)
                width = Math.max(1, (int) Math.round(height * aspectRatio));
            else height = Math.max(1, (int) Math.round(width / aspectRatio));
        }
        return new int[] {width, height};
    }
}
