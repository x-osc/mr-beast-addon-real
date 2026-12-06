package mister.breast.addon.compat;

import meteordevelopment.meteorclient.mixin.AbstractSignEditScreenAccessor;
import meteordevelopment.meteorclient.utils.misc.MeteorStarscript;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.meteordev.starscript.value.Value;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Minecraft 1.21.11 / Meteor 1.21.11 versions of the calls that differ between supported versions.
 * Every versions/<mc>/ folder has a Compat class with exactly these method signatures.
 */
public final class Compat {
    private Compat() {}

    public static int selectedSlot(Inventory inventory) {
        return inventory.getSelectedSlot();
    }

    public static SignBlockEntity getSign(AbstractSignEditScreen screen) {
        return ((AbstractSignEditScreenAccessor) screen).meteor$getSign();
    }

    public static void registerStarscriptFunctions() {
        MeteorStarscript.ss.set("datetime", (ss, argCount) -> {
            String pattern = "yyyy-MM-dd";
            if (argCount == 1) pattern = ss.popString("datetime() format must be a string.");
            else if (argCount > 1) ss.error("datetime() takes 0 or 1 arguments, got %d.", argCount);

            try {
                return Value.string(LocalDateTime.now().format(DateTimeFormatter.ofPattern(pattern)));
            } catch (IllegalArgumentException e) {
                ss.error("Invalid date format '%s'.", pattern);
                return Value.null_();
            }
        });
    }
}
