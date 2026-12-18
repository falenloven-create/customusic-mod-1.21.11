package com.example.menumusic;

import com.example.menumusic.audio.PlaylistPlayer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public class MenuMusicClient implements ClientModInitializer {
	public static final String MOD_ID = "custommenumusic";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private boolean wasInMenu = false;

	@Override
	public void onInitializeClient() {
		Path gameDir = FabricLoader.getInstance().getGameDir();
		Path musicDir = gameDir.resolve("menu_music");
		Path configFile = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".properties");

		PlaylistPlayer player = PlaylistPlayer.INSTANCE;
		player.init(musicDir, configFile);

		ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client, player));
		LOGGER.info("Custom Menu Music: put songs into {}", musicDir);
	}

	private void tick(Minecraft client, PlaylistPlayer player) {
		boolean inMenu = client.level == null;

		// при каждом возвращении в меню пересканируем папку — можно докидывать песни на ходу
		if (inMenu && !wasInMenu) {
			player.reload();
		}
		wasInMenu = inMenu;

		player.setMenuActive(inMenu);

		float master = client.options.getSoundSourceVolume(SoundSource.MASTER);
		float music = client.options.getSoundSourceVolume(SoundSource.MUSIC);
		player.setVolume(master * music);
	}
}
