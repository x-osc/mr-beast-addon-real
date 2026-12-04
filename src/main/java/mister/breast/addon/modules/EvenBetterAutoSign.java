/*
 *  This file was part of the Meteor Tweaks distribution (https://github.com/Declipsonator/Meteor-Tweaks/).
 *  Copyright (c) 2022 Meteor Tweaks.
 *  Licensed Under the GNU Lesser General Public License v3.0
 */
//plz come back meteor tweaks I miss you

package mister.breast.addon.modules;

import meteordevelopment.meteorclient.events.game.OpenScreenEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.mixin.AbstractSignEditScreenAccessor;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.misc.MeteorStarscript;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import mister.breast.addon.MrBeastAddon;
import org.meteordev.starscript.Script;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.function.IntFunction;
import java.util.function.Predicate;

public class EvenBetterAutoSign extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    final SettingGroup sgSign = settings.createGroup("Normal Sign Text");
    final SettingGroup sgPreset = settings.createGroup("Presets");
    final SettingGroup sgSignAura = settings.createGroup("Sign Aura");
    final SettingGroup sgExtra = settings.createGroup("Visible");
    private final SettingGroup sgPlace = settings.createGroup("Auto Place");

    // Some servers (e.g. 2b2t) reject sign update packets sent too soon after the click/swing that opened the sign,
    // so every action is queued and sent with this many ticks between them (same approach as Meteor's AutoSign).
    private final Setting<Integer> packetDelay = sgGeneral.add(new IntSetting.Builder()
            .name("delay")
            .description("The tick delay between sign update / interaction packets.")
            .defaultValue(10)
            .range(0, 100)
            .sliderRange(0, 100)
            .build()
    );

    private final Setting<Boolean> autoPlace = sgPlace.add(new BoolSetting.Builder()
            .name("auto-place")
            .description("Places a sign on the last block you placed or interacted with.")
            .defaultValue(false)
            .build()
    );
    private final Setting<Integer> placeDelay = sgPlace.add(new IntSetting.Builder()
            .name("place-delay")
            .description("Delay between sign placements in ticks.")
            .defaultValue(0)
            .min(0)
            .sliderMax(10)
            .visible(autoPlace::get)
            .build()
    );
    private final Setting<List<Item>> signTypes = sgPlace.add(new ItemListSetting.Builder()
            .name("do-not-place-these-signs")
            .description("Which signs to NOT use when auto-placing.")
            .filter(item -> BuiltInRegistries.ITEM.wrapAsHolder(item).is(ItemTags.SIGNS))
            .visible(autoPlace::get)
            .build()
    );
    private final Setting<Boolean> bothside = sgExtra.add(new BoolSetting.Builder()
            .name("both-sides")
            .description("Write on the rear of the signs as well.")
            .defaultValue(true)
            .build()
    );
    private final Setting<Boolean> differentText = sgExtra.add(new BoolSetting.Builder()
            .name("Different Text On Rear")
            .description("Writes different text on the rear of the sign.")
            .defaultValue(false)
            .build()
    );
    private final Setting<Boolean> usePresets = sgPreset.add(new BoolSetting.Builder()
            .name("use-presets")
            .description("Use the preset list for sign text instead of the line settings (back side still uses line settings)")
            .defaultValue(false)
            .build()
    );
    private final Setting<List<String>> presets = sgPreset.add(new StringListSetting.Builder()
            .name("presets")
            .description("One sign preset per entry, separate sign lines with | character")
            .defaultValue("|||", "{player}|was|here|{datetime()}", ":3 :3 :3 :3 :3 :3 :3|:3 :3 :3 :3 :3 :3 :3|:3 :3 :3 :3 :3 :3 :3|:3 :3 :3 :3 :3 :3 :3")
            .visible(usePresets::get)
            .build()
    );
    @SuppressWarnings("unused")
	private final Setting<Keybind> nextPreset = sgPreset.add(new KeybindSetting.Builder()
            .name("next-preset-bind")
            .description("Switches to the next preset")
            .defaultValue(Keybind.none())
            .action(this::cyclePreset)
            .visible(usePresets::get)
            .build()
    );
    private final Setting<String> lineOne = sgSign.add(new StringSetting.Builder()
            .name("line-one")
            .defaultValue("{player}")
            .visible(() -> !usePresets.get())
            .build()
    );
    private final Setting<String> lineTwo = sgSign.add(new StringSetting.Builder()
            .name("line-two")
            .defaultValue("was here")
            .visible(() -> !usePresets.get())
            .build()
    );
    private final Setting<String> lineThree = sgSign.add(new StringSetting.Builder()
            .name("line-three")
            .defaultValue("")
            .visible(() -> !usePresets.get())
            .build()
    );
    private final Setting<String> lineFour = sgSign.add(new StringSetting.Builder()
            .name("line-four")
            .defaultValue("{datetime(\"dd-MM-yyyy\")}")
            .visible(() -> !usePresets.get())
            .build()
    );
    private final Setting<String> lineOnedif = sgSign.add(new StringSetting.Builder()
            .name("rear-line-one")
            .defaultValue("")
            .visible(differentText::get)
            .build()
    );
    private final Setting<String> lineTwodif = sgSign.add(new StringSetting.Builder()
            .name("rear-line-two")
            .defaultValue("")
            .visible(differentText::get)
            .build()
    );
    private final Setting<String> lineThreedif = sgSign.add(new StringSetting.Builder()
            .name("rear-line-three")
            .defaultValue("")
            .visible(differentText::get)
            .build()
    );
    private final Setting<String> lineFourdif = sgSign.add(new StringSetting.Builder()
            .name("rear-line-four")
            .defaultValue("")
            .visible(differentText::get)
            .build()
    );
    private final Setting<Boolean> signAura = sgSignAura.add(new BoolSetting.Builder()
            .name("sign-aura")
            .description("Automatically edits signs for you")
            .defaultValue(false)
            .build()
    );
    private final Setting<Boolean> signAuraRotate = sgSignAura.add(new BoolSetting.Builder()
            .name("sign-aura-rotate")
            .description("Rotates to signs")
            .defaultValue(true)
            .visible(signAura::get)
            .build()
    );
    private final Setting<Double> signAuraRange = sgSignAura.add(new DoubleSetting.Builder()
            .name("sign-aura-range")
            .description("The interact range")
            .defaultValue(4.0)
            .min(0)
            .max(6)
            .sliderRange(0,6)
            .visible(signAura::get)
            .build()
    );
    private final Setting<Integer> signAuraDelay = sgSignAura.add(new IntSetting.Builder()
            .name("sign-aura-delay")
            .description("Delay between editing signs, in ticks")
            .defaultValue(5)
            .sliderMax(20)
            .visible(signAura::get)
            .build()
    );
    private final Setting<Boolean> autoDye = sgExtra.add(new BoolSetting.Builder()
            .name("auto-dye")
            .description("Dye signs that you place")
            .defaultValue(false)
            .build()
    );
    private final Setting<List<Item>> dyeColors = sgExtra.add(new ItemListSetting.Builder()
            .name("dye-colors")
            .description("What color dyes to dye the sign with.")
            .visible(autoDye::get)
            .filter(this::filter)
            .build()
    );
    private final Setting<Boolean> autoGlow = sgExtra.add(new BoolSetting.Builder()
            .name("auto-glow")
            .description("Makes your signs glow")
            .defaultValue(false)
            .build()
    );

    private final Queue<Runnable> queue = new ArrayDeque<>();
    private int queueTimer = 0;

    // Sign we re-opened to write its back side, and when (expires so a failed re-open doesn't poison later opens)
    private BlockPos pendingRearPos = null;
    private long pendingRearTime = 0;
    private static final long PENDING_REAR_TIMEOUT_MS = 10_000;

    private final ArrayList<BlockPos> openedSigns = new ArrayList<>();
    private int auraTimer = 0;
    private boolean warned = false;
    private BlockPos lastPlacedBlock = null;
    private Direction lastPlacedSide = Direction.UP;
    private int placeTimer = 0;
    private boolean interactingSign = false;
    private int presetIndex = 0;

    public EvenBetterAutoSign() {
        super(MrBeastAddon.CATEGORY, "even-better-auto-sign", "Automatically writes signs and can dye them as well. Credits to MeteorTweaks for the original!");
    }

    @Override
    public void onActivate() {
        resetState();
    }

    @Override
    public void onDeactivate() {
        resetState();
    }

    private void resetState() {
        lastPlacedBlock = null;
        lastPlacedSide = Direction.UP;
        interactingSign = false;
        placeTimer = 0;
        warned = false;
        auraTimer = 0;
        openedSigns.clear();
        pendingRearPos = null;
        queue.clear();
        queueTimer = 0;
    }

    // ---------------------------------------------------------------- helpers

    private boolean isBusy() {
        return !queue.isEmpty() || pendingRearPos != null;
    }

    private BlockHitResult signHit(BlockPos pos, Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false);
    }

    /** Interacts with a block through the game mode so the packet gets a correct sequence id, then swings like vanilla. */
    private void interact(InteractionHand hand, BlockHitResult hit) {
        if (mc.player == null || mc.gameMode == null) return;
        interactingSign = true;
        try {
            var swingAnimation = mc.player.getItemInHand(hand).getInteractAnimation();
            if (mc.gameMode.useItemOn(mc.player, hand, hit) instanceof InteractionResult.Success success
                    && success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
                mc.player.swing(hand, swingAnimation, false);
            }
        } finally {
            interactingSign = false;
        }
    }

    private boolean signExists(BlockPos pos) {
        return mc.level != null && mc.level.getBlockEntity(pos) instanceof SignBlockEntity;
    }

    private boolean inReach(BlockPos pos) {
        return mc.player != null && mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= mc.player.blockInteractionRange();
    }

    private void placeSign(BlockPos targetPos, Direction lastHitSide) {
        if (mc.player == null || mc.gameMode == null || mc.level == null) return;

        FindItemResult signSlot = InvUtils.findInHotbar(itemStack ->
                itemStack.is(ItemTags.SIGNS) && !(itemStack.getItem() instanceof HangingSignItem) && !signTypes.get().contains(itemStack.getItem()));

        if (!signSlot.found()) {
            signSlot = InvUtils.findInHotbar(itemStack ->
                    itemStack.getItem() instanceof HangingSignItem && !signTypes.get().contains(itemStack.getItem()));
        }

        if (!signSlot.found()) {
            info("No sign in hotbar!");
            return;
        }

        boolean isHangingItem = mc.player.getInventory().getItem(signSlot.slot()).getItem() instanceof HangingSignItem;

        // Standing signs go on top of the block; hanging signs hang off the clicked face (or underneath if it was the top).
        Direction sideToClick = isHangingItem ? (lastHitSide == Direction.UP ? Direction.DOWN : lastHitSide) : Direction.UP;

        BlockPos signPos = targetPos.relative(sideToClick);
        if (!mc.level.getBlockState(signPos).canBeReplaced()) return;

        Vec3 hitVec = Vec3.atCenterOf(targetPos).add(
                sideToClick.getStepX() * 0.5,
                sideToClick.getStepY() * 0.5,
                sideToClick.getStepZ() * 0.5);

        InvUtils.swap(signSlot.slot(), true);
        interact(InteractionHand.MAIN_HAND, new BlockHitResult(hitVec, sideToClick, targetPos, false));
        InvUtils.swapBack();
    }

    /** Uses the first item matching the predicate (hotbar, offhand or main inventory) on the sign. */
    private void useItemOnSign(BlockPos pos, Predicate<ItemStack> predicate) {
        if (mc.player == null || !signExists(pos) || !inReach(pos)) return;

        FindItemResult result = InvUtils.find(predicate);
        if (!result.found()) return;

        BlockHitResult hit = signHit(pos, Direction.UP);

        if (result.isOffhand()) {
            interact(InteractionHand.OFF_HAND, hit);
        } else if (result.isHotbar()) {
            InvUtils.swap(result.slot(), true);
            interact(InteractionHand.MAIN_HAND, hit);
            InvUtils.swapBack();
        } else if (result.isMain()) {
            int selected = mc.player.getInventory().getSelectedSlot();
            InvUtils.quickSwap().fromId(selected).to(result.slot());
            interact(InteractionHand.MAIN_HAND, hit);
            InvUtils.quickSwap().fromId(selected).to(result.slot());
        }
    }

    private void queueDecorations(BlockPos pos) {
        if (autoDye.get() && !dyeColors.get().isEmpty()) {
            queue.add(() -> useItemOnSign(pos, stack -> dyeColors.get().contains(stack.getItem())));
        }
        if (autoGlow.get()) {
            queue.add(() -> useItemOnSign(pos, stack -> stack.is(Items.GLOW_INK_SAC)));
        }
    }

    private void cyclePreset() {
        if (!usePresets.get() || presets.get().isEmpty()) return;
        presetIndex = (presetIndex + 1) % presets.get().size();
        info("Sign preset %d/%d: %s", presetIndex + 1, presets.get().size(), presets.get().get(presetIndex));
    }

    private String presetLine(int i) {
        List<String> list = presets.get();
        if (list.isEmpty()) return "";
        String[] parts = list.get(Math.min(presetIndex, list.size() - 1)).split("\\|", -1);
        return i < parts.length ? parts[i].trim() : "";
    }

    private String frontText(int i) {
        if (usePresets.get()) return presetLine(i);
        return List.of(lineOne, lineTwo, lineThree, lineFour).get(i).get();
    }

    private String rearText(int i) {
        return List.of(lineOnedif, lineTwodif, lineThreedif, lineFourdif).get(i).get();
    }

    private List<String> buildLines(IntFunction<String> source) {
        List<String> lines = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            Script script = MeteorStarscript.compile(source.apply(i));
            String text = script == null ? null : MeteorStarscript.run(script);
            lines.add(text == null ? "" : text);
        }
        return lines;
    }

    // ---------------------------------------------------------------- events

    @EventHandler
    private void onSendPacket(PacketEvent.Send event) {
        if (mc.level == null || mc.player == null || !autoPlace.get() || interactingSign) return;
        if (!(event.packet instanceof ServerboundUseItemOnPacket packet)) return;

        // Don't try to stack a sign onto a sign the player is placing / clicking themselves.
        if (mc.player.getItemInHand(packet.hand()).is(ItemTags.SIGNS)) return;

        BlockHitResult hit = packet.hitResult();
        if (hit.getType() != BlockHitResult.Type.BLOCK) return;

        lastPlacedBlock = hit.getBlockPos();
        lastPlacedSide = hit.getDirection();
        placeTimer = placeDelay.get();
    }

    @EventHandler
    private void onPreTick(TickEvent.Pre event) {
        if (mc.player == null || mc.level == null) return;

        boolean holdingHanging = mc.player.getMainHandItem().getItem() instanceof HangingSignItem;
        if (signAura.get() && holdingHanging && !warned) {
            error("Sign Aura does not work properly with hanging signs when holding a hanging sign.");
            warned = true;
        } else if (!holdingHanging) warned = false;

        if (pendingRearPos != null && System.currentTimeMillis() - pendingRearTime > PENDING_REAR_TIMEOUT_MS) {
            pendingRearPos = null;
        }

        if (autoPlace.get() && lastPlacedBlock != null) {
            if (placeTimer > 0) placeTimer--;
            if (placeTimer <= 0 && !isBusy()) {
                placeSign(lastPlacedBlock, lastPlacedSide);
                lastPlacedBlock = null;
            }
        }

        if (auraTimer > 0) auraTimer--;
        if (!signAura.get() || auraTimer > 0 || isBusy()) return;

        for (BlockEntity block : Utils.blockEntities()) {
            if (!(block instanceof SignBlockEntity)) continue;

            BlockPos pos = block.getBlockPos();
            if (openedSigns.contains(pos)) continue;
            if (mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) >= signAuraRange.get()) continue;

            Runnable click = () -> interact(InteractionHand.MAIN_HAND, signHit(pos, Direction.UP));
            if (signAuraRotate.get()) Rotations.rotate(Rotations.getYaw(pos), Rotations.getPitch(pos), click);
            else click.run();

            openedSigns.add(pos);
            auraTimer = signAuraDelay.get();
            break;
        }
    }

    @EventHandler
    private void onPostTick(TickEvent.Post event) {
        // Same as Meteor's AutoSign: keep the timer reset while idle so a freshly queued packet always waits the full
        // delay after the click/swing that opened the sign.
        if (mc.player == null || queue.isEmpty()) {
            queueTimer = 0;
            return;
        }

        if (queueTimer < packetDelay.get()) {
            queueTimer++;
            return;
        }

        queueTimer = 0;
        queue.poll().run();
    }

    @EventHandler
    private void onOpenScreen(OpenScreenEvent event) {
        if (!(event.screen instanceof AbstractSignEditScreen) || mc.player == null || mc.level == null) return;

        SignBlockEntity sign = ((AbstractSignEditScreenAccessor) event.screen).meteor$getSign();
        BlockPos pos = sign.getBlockPos().immutable();
        boolean isRear = pos.equals(pendingRearPos);
        pendingRearPos = null;

        event.cancel();

        if (!isRear) {
            List<String> lines = buildLines(this::frontText);
            queue.add(() -> mc.player.connection.send(new ServerboundSignUpdatePacket(pos, lines, SignTextSlot.FRONT)));

            if (bothside.get()) {
                // Re-open the sign so the server lets us edit it again, then write the back on the next screen open.
                queue.add(() -> {
                    if (!signExists(pos) || !inReach(pos)) return;

                    BlockState state = mc.level.getBlockState(pos);
                    Direction interactSide = Direction.DOWN;
                    if (state.getBlock() instanceof WallHangingSignBlock) {
                        interactSide = state.getValue(WallHangingSignBlock.FACING).getOpposite();
                    } else if (state.getBlock() instanceof CeilingHangingSignBlock) {
                        interactSide = Direction.fromYRot(RotationSegment.convertToDegrees(state.getValue(CeilingHangingSignBlock.ROTATION))).getOpposite();
                    }

                    pendingRearPos = pos;
                    pendingRearTime = System.currentTimeMillis();
                    interact(InteractionHand.MAIN_HAND, signHit(pos, interactSide));
                });
            } else {
                queueDecorations(pos);
            }
        } else {
            List<String> lines = buildLines(differentText.get() ? this::rearText : this::frontText);
            queue.add(() -> mc.player.connection.send(new ServerboundSignUpdatePacket(pos, lines, SignTextSlot.BACK)));
            queueDecorations(pos);
        }
    }

    private boolean filter(Item item) {
        return Items.DYE.white().equals(item)
                || Items.DYE.black().equals(item)
                || Items.DYE.blue().equals(item)
                || Items.DYE.brown().equals(item)
                || Items.DYE.cyan().equals(item)
                || Items.DYE.gray().equals(item)
                || Items.DYE.yellow().equals(item)
                || Items.DYE.red().equals(item)
                || Items.DYE.green().equals(item)
                || Items.DYE.lightBlue().equals(item)
                || Items.DYE.orange().equals(item)
                || Items.DYE.lime().equals(item)
                || Items.DYE.purple().equals(item)
                || Items.DYE.pink().equals(item)
                || Items.DYE.magenta().equals(item)
                || Items.DYE.lightGray().equals(item);
    }
}
