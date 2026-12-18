package com.example.menumusic.audio;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class Mp3Source implements PcmSource {
	private final InputStream in;
	private final Bitstream bitstream;
	private final Decoder decoder = new Decoder();
	private final AudioFormat format;

	private byte[] pending = new byte[0];
	private int pendingPos = 0;
	private boolean finished = false;

	public Mp3Source(Path path) throws IOException {
		this.in = new BufferedInputStream(Files.newInputStream(path));
		this.bitstream = new Bitstream(in);
		try {
			if (!decodeNextFrame()) {
				throw new IOException("Empty or invalid mp3: " + path);
			}
		} catch (JavaLayerException e) {
			throw new IOException(e);
		}
		int ch = decoder.getOutputChannels();
		int rate = decoder.getOutputFrequency();
		this.format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, ch, ch * 2, rate, false);
	}

	private boolean decodeNextFrame() throws JavaLayerException {
		Header h = bitstream.readFrame();
		if (h == null) {
			finished = true;
			return false;
		}
		SampleBuffer out = (SampleBuffer) decoder.decodeFrame(h, bitstream);
		short[] s = out.getBuffer();
		int len = out.getBufferLength();
		byte[] bytes = new byte[len * 2];
		for (int i = 0; i < len; i++) {
			bytes[i * 2] = (byte) (s[i] & 0xFF);
			bytes[i * 2 + 1] = (byte) ((s[i] >> 8) & 0xFF);
		}
		pending = bytes;
		pendingPos = 0;
		bitstream.closeFrame();
		return true;
	}

	@Override
	public AudioFormat format() {
		return format;
	}

	@Override
	public int read(byte[] buf) throws IOException {
		int written = 0;
		try {
			while (written < buf.length) {
				if (pendingPos >= pending.length) {
					if (finished || !decodeNextFrame()) break;
				}
				int n = Math.min(buf.length - written, pending.length - pendingPos);
				System.arraycopy(pending, pendingPos, buf, written, n);
				pendingPos += n;
				written += n;
			}
		} catch (JavaLayerException e) {
			// битый кадр — считаем что трек закончился
			finished = true;
		}
		return written == 0 ? -1 : written;
	}

	@Override
	public void close() throws IOException {
		try {
			bitstream.close();
		} catch (JavaLayerException ignored) {
		}
		in.close();
	}
}
