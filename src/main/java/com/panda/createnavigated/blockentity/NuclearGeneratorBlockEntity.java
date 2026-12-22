package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.util.NuclearFuelHelper;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Portable nuclear generator. Burns 1 Create: New Age nuclear fuel rod for 1200 ticks (1 min),
 * generating FE_PER_TICK (default 1000 FE/t; change to 50 if you intended 1000 FE/second).
 * Also accepts external FE charging and pushes energy to all 6 adjacent neighbors.
 */
public class NuclearGeneratorBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    public static final int ENERGY_CAPACITY = 2_000_000;
    public static final int MAX_TRANSFER = 10_000;
    public static final int FE_PER_TICK = 2000; // Set to 50 if you meant 1000 FE/second instead of 1000 FE/tick

    private int burnTicksRemaining = 0;
    private int syncTickCounter = 0;
    private int lastSyncedEnergy = -1;
    private int lastSyncedBurnTicks = -1;
    private int lastSyncedFuelCount = -1;

    private final SyncedEnergyStorage energyStorage = new SyncedEnergyStorage(ENERGY_CAPACITY, MAX_TRANSFER, MAX_TRANSFER);

    private class SyncedEnergyStorage extends EnergyStorage {
        SyncedEnergyStorage(int capacity, int maxReceive, int maxExtract) {
            super(capacity, maxReceive, maxExtract);
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int accepted = super.receiveEnergy(toReceive, simulate);
            if (accepted > 0 && !simulate) {
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            int extracted = super.extractEnergy(toExtract, simulate);
            if (extracted > 0 && !simulate) {
                setChanged();
            }
            return extracted;
        }

        void setEnergyStored(int value) {
            this.energy = Math.max(0, Math.min(this.capacity, value));
        }
    }

    private final ItemStackHandler fuelInventory = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return NuclearFuelHelper.isNuclearFuel(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            syncToClients();
        }
    };

    public NuclearGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ItemStackHandler getFuelInventory() {
        return fuelInventory;
    }

    public IEnergyStorage getEnergyStorage() {
        return energyStorage;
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

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        int fuelCount = fuelInventory.getStackInSlot(0).getCount();
        int totalTicks = burnTicksRemaining + (fuelCount * NuclearFuelHelper.BURN_TICKS_PER_ROD);
        String burnText = NuclearFuelHelper.formatDuration(totalTicks);
        boolean burning = burnTicksRemaining > 0 && energyStorage.getEnergyStored() < ENERGY_CAPACITY;

        tooltip.add(Component.literal("    Nuclear Generator").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("      Energy: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(energyStorage.getEnergyStored() + " / " + ENERGY_CAPACITY + " FE")
                        .withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("      Output: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(burning ? "+" + FE_PER_TICK + " FE/t" : "Idle")
                        .withStyle(burning ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
        tooltip.add(Component.literal("      Fuel Rods: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(fuelCount)).withStyle(ChatFormatting.AQUA)));
        if (totalTicks > 0) {
            tooltip.add(Component.literal("      Burn Time: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(burnText).withStyle(ChatFormatting.YELLOW)));
        }
        return true;
    }

    public Component getStatusMessage() {
        int fuelCount = fuelInventory.getStackInSlot(0).getCount();
        int totalTicks = burnTicksRemaining + (fuelCount * NuclearFuelHelper.BURN_TICKS_PER_ROD);
        String burnText = NuclearFuelHelper.formatDuration(totalTicks);
        return Component.literal("Nuclear Generator: "
                + energyStorage.getEnergyStored() + " / " + ENERGY_CAPACITY + " FE"
                + (totalTicks > 0 ? " (" + burnText + ", " + fuelCount + " fuel)" : " (Idle, " + fuelCount + " fuel)"));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NuclearGeneratorBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        if (be.burnTicksRemaining > 0 && be.energyStorage.getEnergyStored() < ENERGY_CAPACITY) {
            be.burnTicksRemaining--;
            int room = ENERGY_CAPACITY - be.energyStorage.getEnergyStored();
            int add = Math.min(room, FE_PER_TICK);
            if (add > 0) {
                be.energyStorage.receiveEnergy(add, false);
            }
        }

        if (be.burnTicksRemaining <= 0 && be.energyStorage.getEnergyStored() < ENERGY_CAPACITY) {
            ItemStack fuel = be.fuelInventory.getStackInSlot(0);
            if (!fuel.isEmpty() && NuclearFuelHelper.isNuclearFuel(fuel)) {
                be.burnTicksRemaining = NuclearFuelHelper.BURN_TICKS_PER_ROD;
                be.fuelInventory.extractItem(0, 1, false);
                be.syncToClients();
            }
        }

        // Push FE to adjacent neighbors
        if (be.energyStorage.getEnergyStored() > 0) {
            for (Direction dir : Direction.values()) {
                if (be.energyStorage.getEnergyStored() <= 0) break;
                BlockPos targetPos = pos.relative(dir);
                if (!serverLevel.isLoaded(targetPos)) continue;
                IEnergyStorage neighbor = serverLevel.getCapability(Capabilities.EnergyStorage.BLOCK, targetPos, dir.getOpposite());
                if (neighbor != null && neighbor.canReceive()) {
                    int simulated = be.energyStorage.extractEnergy(MAX_TRANSFER, true);
                    int accepted = neighbor.receiveEnergy(simulated, false);
                    if (accepted > 0) {
                        be.energyStorage.extractEnergy(accepted, false);
                    }
                }
            }
        }

        int currentEnergy = be.energyStorage.getEnergyStored();
        int currentBurnTicks = be.burnTicksRemaining;
        int currentFuelCount = be.fuelInventory.getStackInSlot(0).getCount();
        boolean dirtyForSync = currentEnergy != be.lastSyncedEnergy
                || currentBurnTicks != be.lastSyncedBurnTicks
                || currentFuelCount != be.lastSyncedFuelCount;

        if (dirtyForSync) {
            be.setChanged();
            if (++be.syncTickCounter >= 10) {
                be.syncTickCounter = 0;
                be.syncToClients();
            }
        } else {
            be.syncTickCounter = 0;
        }
    }

    private void syncToClients() {
        setChanged();
        lastSyncedEnergy = energyStorage.getEnergyStored();
        lastSyncedBurnTicks = burnTicksRemaining;
        lastSyncedFuelCount = fuelInventory.getStackInSlot(0).getCount();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Fuel", fuelInventory.serializeNBT(registries));
        tag.putInt("Energy", energyStorage.getEnergyStored());
        tag.putInt("BurnTicks", burnTicksRemaining);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Fuel")) {
            fuelInventory.deserializeNBT(registries, tag.getCompound("Fuel"));
        }
        int savedEnergy = Math.max(0, Math.min(ENERGY_CAPACITY, tag.getInt("Energy")));
        // Directly set internal energy without clamping to MAX_TRANSFER (10,000 FE)
        energyStorage.setEnergyStored(savedEnergy);
        burnTicksRemaining = Math.max(0, tag.getInt("BurnTicks"));
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
