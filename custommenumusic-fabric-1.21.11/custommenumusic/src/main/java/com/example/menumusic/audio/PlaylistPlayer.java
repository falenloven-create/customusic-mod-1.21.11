package com.example.menumusic.audio;

import com.example.menumusic.MenuMusicClient;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Stream;

public final class PlaylistPlayer {
	public static final PlaylistPlayer INSTANCE = new PlaylistPlayer();

	private volatile List<Path> tracks = List.of();
	private volatile boolean menuActive = false;
	private volatile float volume = 1.0f;
	private volatile boolean skip = false;
	private volatile boolean running = false;
	private volatile boolean shuffle = true;

	private Path musicDir;
	private Thread thread;

	private PlaylistPlayer() {
	}

	public void init(Path musicDir, Path configFile) {
		this.musicDir = musicDir;
		try {
			Files.createDirectories(musicDir);
		} catch (IOException e) {
			MenuMusicClient.LOGGER.error("Cannot create music dir", e);
		}
		loadConfig(configFile);
		reload();

		running = true;
		thread = new Thread(this::loop, "CustomMenuMusic-Player");
		thread.setDaemon(true);
		thread.start();
	}

	private void loadConfig(Path file) {
		Properties p = new Properties();
		try {
			if (Files.exists(file)) {
				try (InputStream in = Files.newInputStream(file)) {
					p.load(in);
				}
			} else {
				Files.createDirectories(file.getParent());
				p.setProperty("shuffle", "true");
				try (var out = Files.newOutputStream(file)) {
					p.store(out, "Custom Menu Music (shuffle = true/false)");
				}
			}
		} catch (IOException e) {
			MenuMusicClient.LOGGER.warn("Config error", e);
		}
		shuffle = Boolean.parseBoolean(p.getProperty("shuffle", "true"));
	}

	public void reload() {
		if (musicDir == null) return;
		List<Path> found = new ArrayList<>();
		try (Stream<Path> s = Files.list(musicDir)) {
			s.filter(Files::isRegularFile).filter(PlaylistPlayer::supported).sorted().forEach(found::add);
		} catch (IOException e) {
			MenuMusicClient.LOGGER.warn("Cannot scan music dir", e);
		}
		tracks = List.copyOf(found);
	}

	private static boolean supported(Path p) {
		String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
		return n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav");
	}

	public boolean hasTracks() {
		return !tracks.isEmpty();
	}

	public void setMenuActive(boolean active) {
		this.menuActive = active;
	}

	public void setVolume(float v) {
		this.volume = v;
	}

	public void skip() {
		this.skip = true;
	}

	private void loop() {
		while (running) {
			List<Path> list = tracks;
			if (list.isEmpty()) {
				sleep(500);
				continue;
			}
			List<Path> order = new ArrayList<>(list);
			if (shuffle) Collections.shuffle(order);

			for (Path p : order) {
				if (!running) return;
				waitForMenu();
				skip = false;
				try {
					playTrack(p);
				} catch (Throwable t) {
					MenuMusicClient.LOGGER.warn("Cannot play {}: {}", p.getFileName(), t.toString());
					sleep(1000);
				}
			}
		}
	}

	private void waitForMenu() {
		while (running && !menuActive) sleep(100);
	}

	private PcmSource open(Path p) throws IOException {
		String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
		if (n.endsWith(".mp3")) return new Mp3Source(p);
		if (n.endsWith(".ogg")) return new OggSource(p);
		return new WavSource(p);
	}

	private void playTrack(Path path) throws Exception {
		try (PcmSource src = open(path)) {
			AudioFormat fmt = src.format();
			SourceDataLine line = (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, fmt));
			line.open(fmt);
			line.start();
			try {
				byte[] buf = new byte[8192];
				boolean paused = false;
				while (running && !skip) {
					if (!menuActive) {
						if (!paused) {
							line.stop();
							paused = true;
						}
						sleep(50);
						continue;
					}
					if (paused) {
						line.start();
						paused = false;
					}
					applyVolume(line);
					int n = src.read(buf);
					if (n <= 0) break;
					line.write(buf, 0, n);
				}
				if (!skip && menuActive) line.drain();
			} finally {
				line.stop();
				line.close();
			}
		}
	}

	private void applyVolume(SourceDataLine line) {
		float v = volume;
		try {
			if (line.isControlSupported(BooleanControl.Type.MUTE)) {
				((BooleanControl) line.getControl(BooleanControl.Type.MUTE)).setValue(v <= 0.0001f);
			}
			if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
				FloatControl gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
				float db = (float) (20.0 * Math.log10(Math.max(v, 0.0001f)));
				gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
			}
		} catch (IllegalArgumentException ignored) {
		}
	}

	private static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException ignored) {
			Thread.currentThread().interrupt();
		}
	}
}
