package mister.breast.addon.mixin;

import meteordevelopment.meteorclient.systems.modules.Modules;
import mister.breast.addon.modules.ChatBlocker;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    // Every message stays in the chat history; blocked ones just never become visible lines.
    // This runs for new messages and again for the whole history whenever the chat is rebuilt (rescaleChat),
    // so toggling ChatBlocker shows or hides them without losing anything.
    @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
    private void mrbreast$hideBlocked(GuiMessage message, CallbackInfo ci) {
        ChatBlocker blocker = Modules.get().get(ChatBlocker.class);
        if (blocker != null && blocker.shouldHide(message)) ci.cancel();
    }
}
