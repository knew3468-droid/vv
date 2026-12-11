package Dev.lyricszymu.mixin;

import Dev.lyricszymu.LyricsZymuClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class InGameHudMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void lyricszymu$onRenderHud(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (LyricsZymuClient.getLyricsHudRenderer() != null) {
            LyricsZymuClient.getLyricsHudRenderer().render(graphics);
        }
    }
}
