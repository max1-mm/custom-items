package com.customitems.data;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** Minimal RGBA PNG encoder (no AWT / ImageIO needed). */
public final class PngWriter {
	private PngWriter() {
	}

	public static byte[] encode(int width, int height, int[] argb) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});

		ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
		DataOutputStream h = new DataOutputStream(ihdr);
		h.writeInt(width);
		h.writeInt(height);
		h.writeByte(8); // bit depth
		h.writeByte(6); // RGBA
		h.writeByte(0);
		h.writeByte(0);
		h.writeByte(0);
		writeChunk(out, "IHDR", ihdr.toByteArray());

		byte[] raw = new byte[height * (1 + width * 4)];
		int i = 0;
		for (int y = 0; y < height; y++) {
			raw[i++] = 0; // filter: none
			for (int x = 0; x < width; x++) {
				int c = argb[y * width + x];
				raw[i++] = (byte) (c >> 16);
				raw[i++] = (byte) (c >> 8);
				raw[i++] = (byte) c;
				raw[i++] = (byte) (c >>> 24);
			}
		}
		ByteArrayOutputStream z = new ByteArrayOutputStream();
		try (DeflaterOutputStream d = new DeflaterOutputStream(z)) {
			d.write(raw);
		}
		writeChunk(out, "IDAT", z.toByteArray());
		writeChunk(out, "IEND", new byte[0]);
		return out.toByteArray();
	}

	private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
		DataOutputStream d = new DataOutputStream(out);
		byte[] t = type.getBytes(StandardCharsets.US_ASCII);
		d.writeInt(data.length);
		d.write(t);
		d.write(data);
		CRC32 crc = new CRC32();
		crc.update(t);
		crc.update(data);
		d.writeInt((int) crc.getValue());
	}
}
