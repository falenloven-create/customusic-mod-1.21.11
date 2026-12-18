package com.example.menumusic.mixin;

import com.example.menumusic.audio.PlaylistPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MusicManager.class)
public abstract class MusicTrackerMixin {

	/**
	 * Пока игрок в меню (мира нет) и в папке есть песни — ванильная музыка не играет.
	 */
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void custommenumusic$blockVanillaMenuMusic(CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null && PlaylistPlayer.INSTANCE.hasTracks()) {
			((MusicManager) (Object) this).stopPlaying();
			ci.cancel();
		}
	}
}
