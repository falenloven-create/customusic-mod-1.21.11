package com.example.menumusic.audio;

import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Декодирует .ogg через STBVorbis (LWJGL), который уже есть в Minecraft. */
public class OggSource implements PcmSource {
	private final ByteBuffer data; // должен жить, пока жив декодер
	private final long handle;
	private final int channels;
	private final AudioFormat format;
	private final ShortBuffer chunk =
		ByteBuffer.allocateDirect(65536 * 2).order(ByteOrder.nativeOrder()).asShortBuffer();

	public OggSource(Path path) throws IOException {
		byte[] bytes = Files.readAllBytes(path);
		this.data = ByteBuffer.allocateDirect(bytes.length);
		this.data.put(bytes).flip();

		try (MemoryStack stack = MemoryStack.stackPush()) {
			IntBuffer error = stack.mallocInt(1);
			this.handle = STBVorbis.stb_vorbis_open_memory(data, error, null);
			if (handle == 0L) {
				throw new IOException("Cannot open ogg (stb_vorbis error " + error.get(0) + "): " + path);
			}
			STBVorbisInfo info = STBVorbisInfo.malloc(stack);
			STBVorbis.stb_vorbis_get_info(handle, info);
			this.channels = info.channels();
			int rate = info.sample_rate();
			this.format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16,
				channels, channels * 2, rate, false);
		}
	}

	@Override
	public AudioFormat format() {
		return format;
	}

	@Override
	public int read(byte[] buf) {
		int maxShorts = (buf.length / 2 / channels) * channels;
		chunk.clear();
		chunk.limit(Math.min(maxShorts, chunk.capacity()));

		int frames = STBVorbis.stb_vorbis_get_samples_short_interleaved(handle, channels, chunk);
		if (frames <= 0) return -1;

		int samples = frames * channels;
		for (int i = 0; i < samples; i++) {
			short s = chunk.get(i);
			buf[i * 2] = (byte) (s & 0xFF);
			buf[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
		}
		return samples * 2;
	}

	@Override
	public void close() {
		STBVorbis.stb_vorbis_close(handle);
	}
}
