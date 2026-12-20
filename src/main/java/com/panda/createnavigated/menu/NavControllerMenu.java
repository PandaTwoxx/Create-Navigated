package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RunState;
import com.panda.createnavigated.network.SetGhostLinkPayload;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class NavControllerMenu extends AbstractContainerMenu {

    public enum Tab {
        CARDS,
        LINKS
    }

    public static final int TAB_CARDS = 0;
    public static final int TAB_LINKS = 1;
    public static final int BTN_START = 2;
    public static final int BTN_PAUSE = 3;
    public static final int BTN_STOP = 4;
    public static final int BTN_ADD_PAIR_BASE = 10;    // 10..15 for channels 0..5
    public static final int BTN_REMOVE_PAIR_BASE = 20; // 20..25 for channels 0..5

    public static final int GUI_WIDTH = 264;
    public static final int GUI_HEIGHT = 230;
    public static final int INV_X = 51;
    public static final int INV_Y = 148;
    public static final int HOTBAR_Y = 206;

    public static final int CARDS_DISK_X = 76;
    public static final int CARDS_PLAN_X = 172;
    public static final int CARDS_SLOT_Y = 50;

    public static final int LINKS_START_X = 70;
    public static final int LINKS_START_Y = 30;
    public static final int LINKS_ROW_HEIGHT = 18;
    public static final int LINKS_PAIR_STRIDE = 40;

    private final @Nullable OnboardNavControllerBlockEntity be;
    private final BlockPos blockPos;
    private final Container ghostContainer = new SimpleContainer(OnboardNavControllerBlockEntity.GHOST_LINK_COUNT);
    private final List<GhostLinkSlot> ghostSlots = new ArrayList<>();
    private final int[] syncedPairCounts = new int[OnboardNavControllerBlockEntity.CHANNEL_COUNT];

    private Tab activeTab = Tab.CARDS;
    private int syncedRunState = RunState.STOPPED.ordinal();
    private int syncedStepIndex = 0;

    public NavControllerMenu(MenuType<?> type, int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(type, containerId, playerInv, resolveBlockEntity(playerInv, buf.readBlockPos()));
    }

    public NavControllerMenu(MenuType<?> type, int containerId, Inventory playerInv, @Nullable OnboardNavControllerBlockEntity be) {
        super(type, containerId);
        this.be = be;
        this.blockPos = be != null ? be.getBlockPos() : BlockPos.ZERO;

        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            syncedPairCounts[ch] = be != null ? be.getPairCount(ch) : 1;
        }

        // Card slots (Tab.CARDS)
        if (be != null) {
            addSlot(new SlotItemHandler(be.inventory, 0, CARDS_DISK_X, CARDS_SLOT_Y) {
                @Override
                public boolean mayPlace(@NotNull ItemStack stack) {
                    return stack.is(ModItems.STORAGE_DISK.get());
                }

                @Override
                public boolean isActive() {
                    return activeTab == Tab.CARDS;
                }
            });
            addSlot(new SlotItemHandler(be.inventory, 1, CARDS_PLAN_X, CARDS_SLOT_Y) {
                @Override
                public boolean mayPlace(@NotNull ItemStack stack) {
                    return stack.is(ModItems.ROUTE_PLAN.get());
                }

                @Override
                public boolean isActive() {
                    return activeTab == Tab.CARDS;
                }
            });
        }

        // Ghost Redstone Link slots: 6 channels x up to 4 pairs x 2 items = 48 slots (Tab.LINKS)
        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            for (int pair = 0; pair < OnboardNavControllerBlockEntity.MAX_PAIRS_PER_CHANNEL; pair++) {
                int pairX = LINKS_START_X + pair * LINKS_PAIR_STRIDE;
                int pairY = LINKS_START_Y + ch * LINKS_ROW_HEIGHT;
                for (int col = 0; col < OnboardNavControllerBlockEntity.SLOTS_PER_PAIR; col++) {
                    int ghostIdx = OnboardNavControllerBlockEntity.ghostSlotIndex(ch, pair, col);
                    GhostLinkSlot slot = new GhostLinkSlot(ghostContainer, ghostIdx, pairX + col * 18, pairY, ch, pair, col);
                    ghostSlots.add(slot);
                    addSlot(slot);
                }
            }
        }

        // Player inventory (visible on BOTH tabs)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, INV_X + col * 18, HOTBAR_Y));
        }

        // DataSlot sync: runState + currentStepIndex + pairCounts[6]
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return be != null ? be.getRunState().ordinal() : syncedRunState;
            }

            @Override
            public void set(int value) {
                syncedRunState = value;
            }
        });
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return be != null ? be.getCurrentStepIndex() : syncedStepIndex;
            }

            @Override
            public void set(int value) {
                syncedStepIndex = value;
            }
        });
        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            final int channel = ch;
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return be != null ? be.getPairCount(channel) : syncedPairCounts[channel];
                }

                @Override
                public void set(int value) {
                    syncedPairCounts[channel] = Math.max(1, Math.min(OnboardNavControllerBlockEntity.MAX_PAIRS_PER_CHANNEL, value));
                }
            });
        }
    }

    private static @Nullable OnboardNavControllerBlockEntity resolveBlockEntity(Inventory inv, BlockPos pos) {
        BlockEntity be = inv.player.level().getBlockEntity(pos);
        return be instanceof OnboardNavControllerBlockEntity controller ? controller : null;
    }

    public @Nullable OnboardNavControllerBlockEntity getBlockEntity() {
        return be;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public Tab getActiveTab() {
        return activeTab;
    }

    public void setActiveTab(Tab tab) {
        this.activeTab = tab;
    }

    public RunState getRunState() {
        return RunState.fromOrdinal(syncedRunState);
    }

    public int getCurrentStepIndex() {
        return syncedStepIndex;
    }

    public int getPairCount(int channel) {
        if (channel < 0 || channel >= OnboardNavControllerBlockEntity.CHANNEL_COUNT) return 1;
        if (be != null && be.getLevel() != null && !be.getLevel().isClientSide) {
            return be.getPairCount(channel);
        }
        return syncedPairCounts[channel];
    }

    public List<GhostLinkSlot> getGhostSlots() {
        return Collections.unmodifiableList(ghostSlots);
    }

    public void acceptGhostItem(GhostLinkSlot slot, ItemStack stack) {
        ItemStack copy = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (be != null) {
            be.setGhostLink(slot.getGhostIndex(), copy);
        }
        if (be != null && be.getLevel() != null && be.getLevel().isClientSide) {
            PacketDistributor.sendToServer(new SetGhostLinkPayload(blockPos, slot.getGhostIndex(), copy));
        }
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == TAB_CARDS) {
            setActiveTab(Tab.CARDS);
            return true;
        }
        if (id == TAB_LINKS) {
            setActiveTab(Tab.LINKS);
            return true;
        }
        if (id == BTN_START || id == BTN_PAUSE || id == BTN_STOP) {
            if (!player.level().isClientSide && be != null) {
                if (id == BTN_START) be.startRoute();
                else if (id == BTN_PAUSE) be.pauseRoute();
                else be.stopRoute();
                broadcastChanges();
            }
            return true;
        }
        if (id >= BTN_ADD_PAIR_BASE && id < BTN_ADD_PAIR_BASE + OnboardNavControllerBlockEntity.CHANNEL_COUNT) {
            int ch = id - BTN_ADD_PAIR_BASE;
            if (!player.level().isClientSide && be != null) {
                be.addPair(ch);
                broadcastChanges();
            }
            return true;
        }
        if (id >= BTN_REMOVE_PAIR_BASE && id < BTN_REMOVE_PAIR_BASE + OnboardNavControllerBlockEntity.CHANNEL_COUNT) {
            int ch = id - BTN_REMOVE_PAIR_BASE;
            if (!player.level().isClientSide && be != null) {
                be.removePair(ch);
                broadcastChanges();
            }
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ClickType clickType, @NotNull Player player) {
        if (slotId >= 0 && slotId < slots.size() && slots.get(slotId) instanceof GhostLinkSlot ghostSlot) {
            if (!ghostSlot.isActive()) return;
            ItemStack carried = getCarried();
            if (button == 1 || carried.isEmpty()) {
                // Right-click or empty-hand click clears the ghost slot
                if (be != null) {
                    be.setGhostLink(ghostSlot.getGhostIndex(), ItemStack.EMPTY);
                }
            } else {
                // Non-consuming copy-count-1 placement
                if (be != null) {
                    be.setGhostLink(ghostSlot.getGhostIndex(), carried.copyWithCount(1));
                }
            }
            broadcastChanges();
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean canDragTo(@NotNull Slot slot) {
        return !(slot instanceof GhostLinkSlot);
    }

    @Override
    public boolean canTakeItemForPickAll(@NotNull ItemStack stack, @NotNull Slot slot) {
        return !(slot instanceof GhostLinkSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || slot instanceof GhostLinkSlot) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        int cardSlotCount = be != null ? 2 : 0;
        int playerStart = cardSlotCount + ghostSlots.size();
        int playerEnd = playerStart + 36;

        if (index < cardSlotCount) {
            if (!moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (cardSlotCount == 2) {
                if (stack.is(ModItems.STORAGE_DISK.get())) {
                    if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
                } else if (stack.is(ModItems.ROUTE_PLAN.get())) {
                    if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
                } else {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        if (be == null) return false;
        return SablePoseHelper.distanceSquared(player.level(), player.position(), blockPos) <= 64.0;
    }

    public class GhostLinkSlot extends Slot {
        private final int ghostIndex;
        private final int channel;
        private final int pair;
        private final int col;

        public GhostLinkSlot(Container container, int ghostIndex, int x, int y, int channel, int pair, int col) {
            super(container, ghostIndex, x, y);
            this.ghostIndex = ghostIndex;
            this.channel = channel;
            this.pair = pair;
            this.col = col;
        }

        public int getGhostIndex() {
            return ghostIndex;
        }

        public int getChannel() {
            return channel;
        }

        public int getPair() {
            return pair;
        }

        public int getCol() {
            return col;
        }

        @Override
        public boolean isActive() {
            return activeTab == Tab.LINKS && pair < getPairCount(channel);
        }

        @Override
        public @NotNull ItemStack getItem() {
            return be != null ? be.ghostLinks.get(ghostIndex) : ItemStack.EMPTY;
        }

        @Override
        public void set(@NotNull ItemStack stack) {
            if (be != null) {
                be.setGhostLink(ghostIndex, stack);
            }
        }

        @Override
        public void setChanged() {
            if (be != null) {
                be.setChanged();
            }
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return true;
        }

        @Override
        public boolean mayPickup(@NotNull Player player) {
            return false;
        }
    }
}
