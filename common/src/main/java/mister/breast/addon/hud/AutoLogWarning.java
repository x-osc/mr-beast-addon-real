package mister.breast.addon.hud;

import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.HudElement;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudRenderer;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import mister.breast.addon.MrBeastAddon;

public class AutoLogWarning extends HudElement {
    public static final HudElementInfo<AutoLogWarning> INFO = new HudElementInfo<>(
            MrBeastAddon.HUD_GROUP, "autolog-warning", "Flashes a warning when AutoLog is off.", AutoLogWarning::new);

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<String> text = sgGeneral.add(new StringSetting.Builder()
            .name("text")
            .description("What the warning says.")
            .defaultValue("AUTOLOG IS OFF")
            .build());
    private final Setting<SettingColor> color = sgGeneral.add(new ColorSetting.Builder()
            .name("color")
            .description("Warning text color.")
            .defaultValue(new SettingColor(255, 30, 30))
            .build());
    private final Setting<Integer> flashSpeed = sgGeneral.add(new IntSetting.Builder()
            .name("flash-speed")
            .description("Milliseconds the text stays on (and then off) each flash. 0 disables flashing.")
            .defaultValue(500).min(0).sliderRange(100, 1500)
            .build());
    private final Setting<Boolean> shadow = sgGeneral.add(new BoolSetting.Builder()
            .name("shadow")
            .description("Text shadow.")
            .defaultValue(true)
            .build());
    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
            .name("scale")
            .description("Text scale.")
            .defaultValue(2).min(0.5).sliderRange(0.5, 4)
            .build());

    private Module autoLog;

    public AutoLogWarning() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer renderer) {
        String msg = text.get();
        double s = scale.get() * Hud.get().getTextScale();
        // Keep the box sized even while hidden so it stays put and is easy to grab in the editor.
        setSize(renderer.textWidth(msg, shadow.get(), s), renderer.textHeight(shadow.get(), s));

        if (!isInEditor()) {
            if (isAutoLogOn()) return;
            int period = flashSpeed.get();
            if (period > 0 && (System.currentTimeMillis() / period) % 2 == 1) return;
        }

        renderer.text(msg, x, y, color.get(), shadow.get(), s);
    }

    private boolean isAutoLogOn() {
        // AutoLog lives in a different package depending on the Meteor version, so look it up by name.
        if (autoLog == null) autoLog = Modules.get().get("auto-log");
        return autoLog != null && autoLog.isActive();
    }
}
