package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.menu.NavControllerMenu;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class OnboardNavControllerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CHANNEL_COUNT = 6;
    public static final int GHOST_LINK_COUNT = CHANNEL_COUNT * 2; // 2x6 grid: row * 2 + col
    public static final String[] CHANNEL_LABELS = {
            "Forward",
            "Backward",
            "Steer Left",
            "Steer Right",
            "Up",
            "Down"
    };

    public final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    public final NonNullList<ItemStack> ghostLinks = NonNullList.withSize(GHOST_LINK_COUNT, ItemStack.EMPTY);
    private final int[] outputStrength = new int[CHANNEL_COUNT];
    private final ChannelTransmitter[] transmitters = new ChannelTransmitter[CHANNEL_COUNT];
    private boolean registeredToNetwork = false;

    public OnboardNavControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        for (int row = 0; row < CHANNEL_COUNT; row++) {
            transmitters[row] = new ChannelTransmitter(row);
        }
    }

    public boolean isValidDisk(ItemStack stack) {
        return stack.is(ModItems.STORAGE_DISK.get());
    }

    public Couple<Frequency> getChannelKey(int row) {
        int base = row * 2;
        return Couple.create(
                Frequency.of(ghostLinks.get(base)),
                Frequency.of(ghostLinks.get(base + 1))
        );
    }

    public boolean isChannelConfigured(int row) {
        int base = row * 2;
        return !ghostLinks.get(base).isEmpty() || !ghostLinks.get(base + 1).isEmpty();
    }

    public int getChannelPower(int row) {
        if (row < 0 || row >= CHANNEL_COUNT) return 0;
        return outputStrength[row];
    }

    public void setGhostLink(int index, ItemStack stack) {
        if (index < 0 || index >= GHOST_LINK_COUNT) return;
        int row = index / 2;

        boolean serverSide = level != null && !level.isClientSide && registeredToNetwork;
        if (serverSide) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, transmitters[row]);
        }

        ghostLinks.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));

        if (serverSide && isChannelConfigured(row)) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, transmitters[row]);
        }

        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    public void updateChannelPower(int row, int strength) {
        if (row < 0 || row >= CHANNEL_COUNT) return;
        int clamped = Math.max(0, Math.min(15, strength));
        if (outputStrength[row] == clamped) return;

        outputStrength[row] = clamped;
        if (level != null && !level.isClientSide && registeredToNetwork && isChannelConfigured(row)) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, transmitters[row]);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && !registeredToNetwork) {
            registeredToNetwork = true;
            for (int row = 0; row < CHANNEL_COUNT; row++) {
                if (isChannelConfigured(row)) {
                    Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, transmitters[row]);
                }
            }
        }
    }

    @Override
    public void setRemoved() {
        unregisterAllTransmitters();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        unregisterAllTransmitters();
        super.onChunkUnloaded();
    }

    private void unregisterAllTransmitters() {
        if (level != null && !level.isClientSide && registeredToNetwork) {
            for (int row = 0; row < CHANNEL_COUNT; row++) {
                Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, transmitters[row]);
            }
        }
        registeredToNetwork = false;
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("block.createnavigated.onboard_nav_controller");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new NavControllerMenu(ModMenus.NAV_CONTROLLER.get(), id, inv, this);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));

        ListTag ghosts = new ListTag();
        for (int i = 0; i < ghostLinks.size(); i++) {
            ItemStack stack = ghostLinks.get(i);
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Slot", i);
                entry.put("Item", stack.saveOptional(registries));
                ghosts.add(entry);
            }
        }
        tag.put("GhostLinks", ghosts);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }

        for (int i = 0; i < GHOST_LINK_COUNT; i++) {
            ghostLinks.set(i, ItemStack.EMPTY);
        }
        if (tag.contains("GhostLinks", Tag.TAG_LIST)) {
            ListTag ghosts = tag.getList("GhostLinks", Tag.TAG_COMPOUND);
            for (Tag raw : ghosts) {
                CompoundTag entry = (CompoundTag) raw;
                int slot = entry.getInt("Slot");
                if (slot >= 0 && slot < GHOST_LINK_COUNT && entry.contains("Item", Tag.TAG_COMPOUND)) {
                    ItemStack parsed = ItemStack.parseOptional(registries, entry.getCompound("Item"));
                    ghostLinks.set(slot, parsed.isEmpty() ? ItemStack.EMPTY : parsed.copyWithCount(1));
                }
            }
        }
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private class ChannelTransmitter implements IRedstoneLinkable {
        private final int row;

        ChannelTransmitter(int row) {
            this.row = row;
        }

        @Override
        public int getTransmittedStrength() {
            return outputStrength[row];
        }

        @Override
        public void setReceivedStrength(int power) {
            // Transmitter only
        }

        @Override
        public boolean isListening() {
            return false;
        }

        @Override
        public boolean isAlive() {
            return !isRemoved() && level != null;
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return getChannelKey(row);
        }

        @Override
        public BlockPos getLocation() {
            return getBlockPos();
        }
    }
}
