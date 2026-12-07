package mister.breast.addon;

import com.mojang.logging.LogUtils;
import meteordevelopment.meteorclient.addons.GithubRepo;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.HudGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import mister.breast.addon.compat.Compat;
import mister.breast.addon.hud.AutoLogWarning;
import mister.breast.addon.modules.AutoPortal;
import mister.breast.addon.modules.ChatBlocker;
import mister.breast.addon.modules.EvenBetterAutoSign;
import mister.breast.addon.modules.PortalTrapper;

import org.slf4j.Logger;

public class MrBeastAddon extends MeteorAddon {
    public static final Logger LOG = LogUtils.getLogger();
    public static final Category CATEGORY = new Category("MrBeastAddon");
    public static final HudGroup HUD_GROUP = new HudGroup("MrBeastAddon");

    @Override
    public void onInitialize() {
        LOG.info("Initializing Mr Beast Meteor Addon (Real) (Not Clickbait)");

        Modules.get().add(new EvenBetterAutoSign());
        Modules.get().add(new AutoPortal());
        Modules.get().add(new PortalTrapper());
        Modules.get().add(new ChatBlocker());

        Hud.get().register(AutoLogWarning.INFO);

        Compat.registerStarscriptFunctions();
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "mister.breast";
    }

    @Override
    public GithubRepo getRepo() {
        return new GithubRepo("x-osc", "mr-beast-addon-real");
    }
}
