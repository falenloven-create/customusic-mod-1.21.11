package com.example.menumusic.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.nio.file.Path;

public class WavSource implements PcmSource {
	private final AudioInputStream stream;

	public WavSource(Path path) throws IOException {
		try {
			AudioInputStream raw = AudioSystem.getAudioInputStream(path.toFile());
			AudioFormat src = raw.getFormat();
			AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
				src.getSampleRate(), 16, src.getChannels(), src.getChannels() * 2, src.getSampleRate(), false);
			this.stream = AudioSystem.getAudioInputStream(target, raw);
		} catch (UnsupportedAudioFileException e) {
			throw new IOException(e);
		}
	}

	@Override
	public AudioFormat format() {
		return stream.getFormat();
	}

	@Override
	public int read(byte[] buf) throws IOException {
		return stream.read(buf, 0, buf.length);
	}

	@Override
	public void close() throws IOException {
		stream.close();
	}
}
