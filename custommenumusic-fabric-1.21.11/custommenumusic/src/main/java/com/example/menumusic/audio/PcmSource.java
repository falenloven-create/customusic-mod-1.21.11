package com.example.menumusic.audio;

import javax.sound.sampled.AudioFormat;
import java.io.Closeable;
import java.io.IOException;

/** Источник PCM (16 бит, signed, little-endian). */
public interface PcmSource extends Closeable {
	AudioFormat format();

	/** @return число прочитанных байт, либо -1 в конце трека */
	int read(byte[] buf) throws IOException;
}
