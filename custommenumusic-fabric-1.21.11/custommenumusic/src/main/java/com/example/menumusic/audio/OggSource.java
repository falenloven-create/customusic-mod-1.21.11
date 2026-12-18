package com.example.menumusic.audio;

import com.mojang.blaze3d.audio.OggAudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Декодирует .ogg встроенным в Minecraft декодером (stb_vorbis). */
public class OggSource implements PcmSource {
	private final InputStream in;
	private final OggAudioStream stream;
	private ByteBuffer current;

	public OggSource(Path path) throws IOException {
		this.in = new BufferedInputStream(Files.newInputStream(path));
		this.stream = new OggAudioStream(in);
	}

	@Override
	public AudioFormat format() {
		return stream.getFormat();
	}

	@Override
	public int read(byte[] buf) throws IOException {
		if (current == null || !current.hasRemaining()) {
			current = stream.read(buf.length);
			if (current == null || !current.hasRemaining()) return -1;
		}
		int n = Math.min(buf.length, current.remaining());
		current.get(buf, 0, n);
		return n;
	}

	@Override
	public void close() throws IOException {
		stream.close();
		in.close();
	}
}
