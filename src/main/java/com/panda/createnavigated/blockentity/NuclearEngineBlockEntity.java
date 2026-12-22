package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.util.NuclearFuelHelper;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Portable Create-compatible nuclear generator engine.
 * Burns 1 Create: New Age nuclear fuel rod for 1200 ticks (1 min) at 256 RPM.
 * Stress capacity: 256.0F SU/RPM -> 65,536 SU total at 256 RPM.
 */
public class NuclearEngineBlockEntity extends GeneratingKineticBlockEntity implements IHaveGoggleInformation {
    public static final float GENERATED_RPM = 256.0F;
    public static final float STRESS_CAPACITY_PER_RPM = 256.0F;

    private int burnTicksRemaining = 0;
    private int syncTickCounter = 0;

    private final ItemStackHandler fuelInventory = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return NuclearFuelHelper.isNuclearFuel(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            sendData();
        }
    };

    public NuclearEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ItemStackHandler getFuelInventory() {
        return fuelInventory;
    }

    public boolean isRunning() {
        return burnTicksRemaining > 0;
    }

    public int getBurnTicksRemaining() {
        return burnTicksRemaining;
    }

    public ItemStack tryInsertFuel(ItemStack stack) {
        if (!NuclearFuelHelper.isNuclearFuel(stack)) {
            return stack;
        }
        return fuelInventory.insertItem(0, stack, false);
    }

    public Component getStatusMessage() {
        int fuelCount = fuelInventory.getStackInSlot(0).getCount();
        int totalTicks = burnTicksRemaining + (fuelCount * NuclearFuelHelper.BURN_TICKS_PER_ROD);
        String burnText = NuclearFuelHelper.formatDuration(totalTicks);
        return Component.literal(isRunning()
                ? "Nuclear Engine: 256 RPM (" + burnText + " left, " + fuelCount + " fuel)"
                : "Nuclear Engine: Idle (" + fuelCount + " fuel)");
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }

        boolean wasRunning = burnTicksRemaining > 0;
        if (burnTicksRemaining > 0) {
            burnTicksRemaining--;
        }

        if (burnTicksRemaining <= 0) {
            ItemStack fuel = fuelInventory.getStackInSlot(0);
            if (!fuel.isEmpty() && NuclearFuelHelper.isNuclearFuel(fuel)) {
                // Set burn ticks BEFORE extractItem so onContentsChanged never flashes {fuel=0, burnTicks=0}
                burnTicksRemaining = NuclearFuelHelper.BURN_TICKS_PER_ROD;
                fuelInventory.extractItem(0, 1, false);
            }
        }

        boolean isNowRunning = burnTicksRemaining > 0;
        if (wasRunning != isNowRunning) {
            syncTickCounter = 0;
            updateGeneratedRotation();
            setChanged();
            notifyUpdate();
        } else if (isNowRunning && ++syncTickCounter >= 10) {
            syncTickCounter = 0;
            setChanged();
            notifyUpdate();
        }
    }

    @Override
    public float getGeneratedSpeed() {
        return isRunning() ? GENERATED_RPM : 0.0F;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        int fuelCount = fuelInventory.getStackInSlot(0).getCount();
        int totalTicks = burnTicksRemaining + (fuelCount * NuclearFuelHelper.BURN_TICKS_PER_ROD);
        String burnText = NuclearFuelHelper.formatDuration(totalTicks);

        tooltip.add(Component.literal("    Nuclear Engine").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("      State: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(isRunning() ? "Running" : "Idle")
                        .withStyle(isRunning() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
        tooltip.add(Component.literal("      Fuel Rods: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(fuelCount)).withStyle(ChatFormatting.AQUA)));
        if (totalTicks > 0) {
            tooltip.add(Component.literal("      Burn Time: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(burnText).withStyle(ChatFormatting.YELLOW)));
        }

        // Append Create's standard RPM / Stress Capacity readout
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    @Override
    public float calculateAddedStressCapacity() {
        return isRunning() ? STRESS_CAPACITY_PER_RPM : 0.0F;
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.put("Fuel", fuelInventory.serializeNBT(registries));
        compound.putInt("BurnTicks", burnTicksRemaining);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        if (compound.contains("Fuel")) {
            fuelInventory.deserializeNBT(registries, compound.getCompound("Fuel"));
        }
        burnTicksRemaining = Math.max(0, compound.getInt("BurnTicks"));
    }
}
