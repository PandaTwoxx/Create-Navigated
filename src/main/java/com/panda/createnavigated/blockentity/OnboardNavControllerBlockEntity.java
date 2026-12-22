package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.item.StorageDiskItem;
import com.panda.createnavigated.menu.NavControllerMenu;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.RouteInstruction;
import com.panda.createnavigated.route.RouteMode;
import com.panda.createnavigated.route.RoutePlanData;
import com.panda.createnavigated.route.nav.NavControllerRunner;
import com.panda.createnavigated.route.nav.SablePoseHelper;
import com.panda.createnavigated.route.network.IRouteNetworkHost;
import com.panda.createnavigated.route.network.NetworkControllerSnapshot;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import com.panda.createnavigated.route.network.RouteNetworkSavedData;
import com.panda.createnavigated.storage.StorageDiskData;
import com.panda.createnavigated.storage.StorageDiskData.MapEntry;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class OnboardNavControllerBlockEntity extends BlockEntity implements MenuProvider, IRouteNetworkHost {
    public static final int CHANNEL_COUNT = 6;
    public static final int MAX_PAIRS_PER_CHANNEL = 4;
    public static final int SLOTS_PER_PAIR = 2;
    public static final int GHOST_LINK_COUNT = CHANNEL_COUNT * MAX_PAIRS_PER_CHANNEL * SLOTS_PER_PAIR;
    public static final long RADAR_TARGET_STALE_TICKS = 40L;

    public record RadarTarget(
            BlockPos sourcePos,
            UUID targetId,
            String targetName,
            Vec3 position,
            long updatedAtGameTime
    ) {}

    public static final String[] CHANNEL_LABELS = {
            "Forward",
            "Backward",
            "Steer Left",
            "Steer Right",
            "Up",
            "Down"
    };

    public static final String[] PLANE_CHANNEL_LABELS = {
            "Pull Up",
            "Pull Down",
            "Roll Left",
            "Roll Right",
            "-",
            "-"
    };

    public enum RunState {
        STOPPED,
        RUNNING,
        PAUSED;

        public static RunState fromOrdinal(int ordinal) {
            RunState[] values = values();
            return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : STOPPED;
        }
    }

    public final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == 1) {
                stopRoute();
            }
        }
    };

    public final NonNullList<ItemStack> ghostLinks = NonNullList.withSize(GHOST_LINK_COUNT, ItemStack.EMPTY);
    private final int[] pairCounts = new int[CHANNEL_COUNT];
    private final int[] outputStrength = new int[CHANNEL_COUNT];
    private final ChannelTransmitter[][] transmitters = new ChannelTransmitter[CHANNEL_COUNT][MAX_PAIRS_PER_CHANNEL];
    private final NavControllerRunner runner = new NavControllerRunner();
    private RunState runState = RunState.STOPPED;
    private boolean registeredToNetwork = false;
    private @Nullable UUID routeNetworkId;
    private @Nullable RadarTarget activeRadarTarget;
    private int manualOverrideTicks = 0;

    public OnboardNavControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
            pairCounts[ch] = 1;
            for (int pair = 0; pair < MAX_PAIRS_PER_CHANNEL; pair++) {
                transmitters[ch][pair] = new ChannelTransmitter(ch, pair);
            }
        }
    }

    public static int ghostSlotIndex(int channel, int pair, int col) {
        return ((channel * MAX_PAIRS_PER_CHANNEL) + pair) * SLOTS_PER_PAIR + col;
    }

    public static int channelFromGhostSlot(int index) {
        return index / (MAX_PAIRS_PER_CHANNEL * SLOTS_PER_PAIR);
    }

    public static int pairFromGhostSlot(int index) {
        return (index / SLOTS_PER_PAIR) % MAX_PAIRS_PER_CHANNEL;
    }

    public static int colFromGhostSlot(int index) {
        return index % SLOTS_PER_PAIR;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OnboardNavControllerBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (be.runState == RunState.RUNNING) {
            be.manualOverrideTicks = 0;
            be.runner.tick(serverLevel, be);
        } else if (be.manualOverrideTicks > 0) {
            be.manualOverrideTicks--;
            if (be.manualOverrideTicks == 0) {
                be.zeroAllOutputs();
            }
        }
    }

    // --- Run state controls ---

    public RunState getRunState() {
        return runState;
    }

    public int getCurrentStepIndex() {
        return runner.getInstructionIndex();
    }

    public void setRunState(RunState next) {
        if (this.runState == next) return;
        this.runState = next;
        if (next == RunState.RUNNING) {
            this.manualOverrideTicks = 0;
        } else {
            zeroAllOutputs();
        }
        syncToClients();
    }

    public void startRoute() {
        setRunState(RunState.RUNNING);
    }

    public void pauseRoute() {
        if (runState == RunState.RUNNING) {
            setRunState(RunState.PAUSED);
        }
    }

    public void stopRoute() {
        manualOverrideTicks = 0;
        runner.reset();
        zeroAllOutputs();
        setRunState(RunState.STOPPED);
    }

    /**
     * Applies a short timed manual channel pulse from a Remote Contraption Controller.
     * Automatically pauses an active route so automated logic does not fight the operator,
     * and zeroes all channels when the pulse expires.
     */
    public void applyManualOverride(int channel, int strength, int durationTicks) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return;
        if (runState == RunState.RUNNING) {
            setRunState(RunState.PAUSED);
        }
        zeroAllOutputs();
        int clamped = Math.max(0, Math.min(15, strength));
        if (clamped > 0 && durationTicks > 0) {
            updateChannelPower(channel, clamped);
            manualOverrideTicks = Math.max(1, Math.min(60, durationTicks));
        } else {
            manualOverrideTicks = 0;
        }
    }

    public @Nullable RoutePlanData getRoutePlanData() {
        ItemStack plan = inventory.getStackInSlot(1);
        if (plan.getItem() instanceof RoutePlanItem) {
            return RoutePlanItem.getData(plan);
        }
        return null;
    }

    public void applyRemoteRoutePlan(RoutePlanData data) {
        ItemStack current = inventory.getStackInSlot(1);
        if (current.getItem() instanceof RoutePlanItem) {
            RoutePlanItem.setData(current, data);
            stopRoute();
            syncToClients();
        } else {
            ItemStack created = new ItemStack(ModItems.ROUTE_PLAN.get());
            RoutePlanItem.setData(created, data);
            inventory.setStackInSlot(1, created);
            syncToClients();
        }
    }

    public NetworkControllerSnapshot buildNetworkSnapshot(ServerLevel serverLevel) {
        BlockPos worldPos = SablePoseHelper.projectBlockPos(serverLevel, getBlockPos());
        ItemStack planStack = inventory.getStackInSlot(1);
        boolean hasPlan = planStack.getItem() instanceof RoutePlanItem;
        RouteMode mode = RouteMode.MODE_2D;
        ControlMode controlMode = ControlMode.STANDARD;
        int stepCount = 0;
        String stepSummary = hasPlan ? "Ready" : "No route plan";

        if (hasPlan) {
            RoutePlanData data = RoutePlanItem.getData(planStack);
            mode = data.config().mode();
            controlMode = data.config().controlMode();
            stepCount = data.instructions().size();
            if (stepCount == 0) {
                stepSummary = "Empty plan";
            } else {
                int idx = Math.max(0, Math.min(stepCount - 1, runner.getInstructionIndex()));
                RouteInstruction inst = data.instructions().get(idx);
                stepSummary = inst.summary();
            }
        }

        int[] powers = new int[CHANNEL_COUNT];
        System.arraycopy(outputStrength, 0, powers, 0, CHANNEL_COUNT);

        RadarTarget radar = getActiveRadarTarget(serverLevel);
        String radarName = radar != null ? radar.targetName() : "";

        return new NetworkControllerSnapshot(
                getBlockPos(),
                serverLevel.dimension(),
                true,
                worldPos,
                runState,
                runner.getInstructionIndex(),
                stepCount,
                stepSummary,
                powers,
                getKnownMapSize(serverLevel),
                radarName,
                hasPlan,
                mode,
                controlMode
        );
    }

    private void zeroAllOutputs() {
        for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
            updateChannelPower(ch, 0);
        }
    }

    // --- Route Network host ---

    @Override
    public RouteNetworkNodeType getRouteNetworkNodeType() {
        return RouteNetworkNodeType.ONBOARD_CONTROLLER;
    }

    @Override
    public void onRouteNetworkChanged(@Nullable UUID networkId) {
        this.routeNetworkId = networkId;
        setChanged();
    }

    public @Nullable UUID getRouteNetworkId() {
        return routeNetworkId;
    }

    // --- Live Radar target tracking ---

    public void updateRadarTarget(BlockPos sourcePos, UUID targetId, String targetName, Vec3 position, long gameTime) {
        this.activeRadarTarget = new RadarTarget(sourcePos.immutable(), targetId, targetName, position, gameTime);
    }

    public void clearRadarTarget(BlockPos sourcePos) {
        if (this.activeRadarTarget != null && this.activeRadarTarget.sourcePos().equals(sourcePos)) {
            this.activeRadarTarget = null;
        }
    }

    public @Nullable RadarTarget getActiveRadarTarget(ServerLevel serverLevel) {
        if (this.activeRadarTarget == null) {
            return null;
        }
        if (serverLevel.getGameTime() - this.activeRadarTarget.updatedAtGameTime() > RADAR_TARGET_STALE_TICKS) {
            this.activeRadarTarget = null;
            return null;
        }
        return this.activeRadarTarget;
    }

    public record ActiveTarget(Vec3 position, String label, boolean ballistic) {}

    /**
     * Resolves the controller's active aiming target for linked Gimbals:
     * uses a live Radar lock if active on FOLLOW_RADAR (or available while no waypoint
     * is running), otherwise the current GO_TO_WAYPOINT / RETURN_TO_DOCK destination.
     */
    public @Nullable ActiveTarget getActiveAimTarget(ServerLevel serverLevel) {
        RadarTarget radar = getActiveRadarTarget(serverLevel);
        ItemStack planStack = inventory.getStackInSlot(1);
        if (!(planStack.getItem() instanceof RoutePlanItem)) {
            return radar != null ? new ActiveTarget(radar.position(), "Radar: " + radar.targetName(), false) : null;
        }

        RoutePlanData plan = RoutePlanItem.getData(planStack);
        boolean ballistic = plan.config().mode() == RouteMode.MODE_3D && plan.config().ballisticTrajectory();
        var instructions = plan.instructions();
        if (instructions.isEmpty()) {
            return radar != null ? new ActiveTarget(radar.position(), "Radar: " + radar.targetName(), ballistic) : null;
        }

        int idx = Math.max(0, Math.min(instructions.size() - 1, runner.getInstructionIndex()));
        RouteInstruction current = instructions.get(idx);
        if (current.type() == RouteInstruction.InstructionType.FOLLOW_RADAR && radar != null) {
            return new ActiveTarget(radar.position(), "Radar: " + radar.targetName(), ballistic);
        }
        if (current.type() == RouteInstruction.InstructionType.GO_TO_WAYPOINT) {
            String name = current.label().isBlank() ? "Waypoint" : current.label();
            return new ActiveTarget(Vec3.atCenterOf(current.pos()), name, ballistic);
        }
        if (current.type() == RouteInstruction.InstructionType.RETURN_TO_DOCK && plan.config().hasDock()) {
            return new ActiveTarget(Vec3.atCenterOf(plan.config().dockPos()), "Dock", ballistic);
        }

        // Fallback: search instructions from current index for next waypoint/dock/radar target
        for (int offset = 1; offset <= instructions.size(); offset++) {
            RouteInstruction inst = instructions.get((idx + offset) % instructions.size());
            if (inst.type() == RouteInstruction.InstructionType.FOLLOW_RADAR && radar != null) {
                return new ActiveTarget(radar.position(), "Radar: " + radar.targetName(), ballistic);
            }
            if (inst.type() == RouteInstruction.InstructionType.GO_TO_WAYPOINT) {
                String name = inst.label().isBlank() ? "Waypoint" : inst.label();
                return new ActiveTarget(Vec3.atCenterOf(inst.pos()), name, ballistic);
            }
            if (inst.type() == RouteInstruction.InstructionType.RETURN_TO_DOCK && plan.config().hasDock()) {
                return new ActiveTarget(Vec3.atCenterOf(plan.config().dockPos()), "Dock", ballistic);
            }
        }
        return radar != null ? new ActiveTarget(radar.position(), "Radar: " + radar.targetName(), ballistic) : null;
    }

    public ControlMode getActiveControlMode() {
        ItemStack plan = inventory.getStackInSlot(1);
        if (plan.getItem() instanceof RoutePlanItem) {
            return RoutePlanItem.getData(plan).config().controlMode();
        }
        return ControlMode.STANDARD;
    }

    public String getChannelLabel(int channel) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return "-";
        return getActiveControlMode() == ControlMode.PLANE
                ? PLANE_CHANNEL_LABELS[channel]
                : CHANNEL_LABELS[channel];
    }

    // --- Storage Disk / shared map ---

    public boolean isValidDisk(ItemStack stack) {
        return stack.is(ModItems.STORAGE_DISK.get());
    }

    public boolean isStorageDiskFull() {
        ItemStack disk = inventory.getStackInSlot(0);
        if (!(disk.getItem() instanceof StorageDiskItem)) {
            return true;
        }
        return StorageDiskItem.getData(disk).isFull();
    }

    /**
     * Records a scanned block into the shared Route Network map and (if not already stored
     * on the network) into the controller's installed Storage Disk up to 1,000 entries.
     */
    public boolean recordSeenBlock(ServerLevel serverLevel, BlockPos pos, ResourceLocation blockId, boolean solid) {
        if (routeNetworkId != null) {
            RouteNetworkSavedData netData = RouteNetworkSavedData.get(serverLevel);
            if (netData.hasBlockOnNetwork(routeNetworkId, pos)) {
                return false;
            }
            netData.recordNetworkBlock(routeNetworkId, pos, blockId, solid);
        }

        ItemStack disk = inventory.getStackInSlot(0);
        if (!(disk.getItem() instanceof StorageDiskItem)) {
            return false;
        }
        StorageDiskData current = StorageDiskItem.getData(disk);
        StorageDiskData updated = current.withEntry(pos, blockId, solid);
        if (updated != current) {
            StorageDiskItem.setData(disk, updated);
            setChanged();
            return true;
        }
        return false;
    }

    public @Nullable MapEntry lookupKnownMapEntry(ServerLevel serverLevel, BlockPos pos) {
        ItemStack disk = inventory.getStackInSlot(0);
        if (disk.getItem() instanceof StorageDiskItem) {
            MapEntry local = StorageDiskItem.getData(disk).getEntry(pos);
            if (local != null) {
                return local;
            }
        }
        if (routeNetworkId != null) {
            return RouteNetworkSavedData.get(serverLevel).getNetworkMapEntry(routeNetworkId, pos);
        }
        return null;
    }

    /**
     * Builds a combined O(1) lookup snapshot of the Route Network shared map and local
     * Storage Disk entries (local entries override shared ones on conflict).
     */
    public Map<BlockPos, MapEntry> getKnownMapSnapshot(ServerLevel serverLevel) {
        Map<BlockPos, MapEntry> snapshot = new HashMap<>();
        if (routeNetworkId != null) {
            RouteNetworkSavedData.NetworkRecord rec = RouteNetworkSavedData.get(serverLevel).getNetwork(routeNetworkId);
            if (rec != null) {
                snapshot.putAll(rec.getSharedMap());
            }
        }
        ItemStack disk = inventory.getStackInSlot(0);
        if (disk.getItem() instanceof StorageDiskItem) {
            for (MapEntry entry : StorageDiskItem.getData(disk).entries()) {
                snapshot.put(entry.pos(), entry);
            }
        }
        return snapshot;
    }

    public int getKnownMapSize(ServerLevel serverLevel) {
        int size = 0;
        if (routeNetworkId != null) {
            RouteNetworkSavedData.NetworkRecord rec = RouteNetworkSavedData.get(serverLevel).getNetwork(routeNetworkId);
            if (rec != null) {
                size += rec.getSharedMapSize();
            }
        }
        ItemStack disk = inventory.getStackInSlot(0);
        if (disk.getItem() instanceof StorageDiskItem) {
            size += StorageDiskItem.getData(disk).size();
        }
        return size;
    }

    // --- Multi-pair Redstone Link channels ---

    public int getPairCount(int channel) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return 1;
        return pairCounts[channel];
    }

    public boolean addPair(int channel) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return false;
        if (pairCounts[channel] >= MAX_PAIRS_PER_CHANNEL) return false;
        pairCounts[channel]++;
        syncToClients();
        return true;
    }

    public boolean removePair(int channel) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return false;
        if (pairCounts[channel] <= 1) return false;

        int removedPair = pairCounts[channel] - 1;
        boolean serverSide = level != null && !level.isClientSide && registeredToNetwork;
        if (serverSide) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, transmitters[channel][removedPair]);
        }
        ghostLinks.set(ghostSlotIndex(channel, removedPair, 0), ItemStack.EMPTY);
        ghostLinks.set(ghostSlotIndex(channel, removedPair, 1), ItemStack.EMPTY);
        pairCounts[channel]--;
        syncToClients();
        return true;
    }

    public Couple<Frequency> getChannelKey(int channel, int pair) {
        int base = ghostSlotIndex(channel, pair, 0);
        return Couple.create(
                Frequency.of(ghostLinks.get(base)),
                Frequency.of(ghostLinks.get(base + 1))
        );
    }

    public boolean isChannelPairConfigured(int channel, int pair) {
        if (channel < 0 || channel >= CHANNEL_COUNT || pair < 0 || pair >= pairCounts[channel]) {
            return false;
        }
        int base = ghostSlotIndex(channel, pair, 0);
        return !ghostLinks.get(base).isEmpty() || !ghostLinks.get(base + 1).isEmpty();
    }

    public boolean isChannelConfigured(int channel) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return false;
        for (int pair = 0; pair < pairCounts[channel]; pair++) {
            if (isChannelPairConfigured(channel, pair)) return true;
        }
        return false;
    }

    public int getChannelPower(int channel) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return 0;
        return outputStrength[channel];
    }

    public void setGhostLink(int index, ItemStack stack) {
        if (index < 0 || index >= GHOST_LINK_COUNT) return;
        int channel = channelFromGhostSlot(index);
        int pair = pairFromGhostSlot(index);

        boolean serverSide = level != null && !level.isClientSide && registeredToNetwork;
        if (serverSide) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, transmitters[channel][pair]);
        }

        ghostLinks.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));

        if (serverSide && isChannelPairConfigured(channel, pair)) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, transmitters[channel][pair]);
        }

        syncToClients();
    }

    public void setGhostLink(int channel, int pair, int col, ItemStack stack) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return;
        if (pair < 0 || pair >= MAX_PAIRS_PER_CHANNEL) return;
        if (col < 0 || col >= SLOTS_PER_PAIR) return;
        setGhostLink(ghostSlotIndex(channel, pair, col), stack);
    }

    public void updateChannelPower(int channel, int strength) {
        if (channel < 0 || channel >= CHANNEL_COUNT) return;
        int clamped = Math.max(0, Math.min(15, strength));
        if (outputStrength[channel] == clamped) return;

        outputStrength[channel] = clamped;
        if (level != null && !level.isClientSide && registeredToNetwork) {
            for (int pair = 0; pair < pairCounts[channel]; pair++) {
                if (isChannelPairConfigured(channel, pair)) {
                    Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, transmitters[channel][pair]);
                }
            }
        }
    }

    private void syncToClients() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && !registeredToNetwork) {
            registeredToNetwork = true;
            for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
                for (int pair = 0; pair < pairCounts[ch]; pair++) {
                    if (isChannelPairConfigured(ch, pair)) {
                        Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, transmitters[ch][pair]);
                    }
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
            for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
                for (int pair = 0; pair < MAX_PAIRS_PER_CHANNEL; pair++) {
                    Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, transmitters[ch][pair]);
                }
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
        if (routeNetworkId != null) {
            tag.putUUID("RouteNetworkId", routeNetworkId);
        }
        tag.putInt("RunState", runState.ordinal());
        tag.putIntArray("PairCounts", pairCounts.clone());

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
        tag.put("GhostLinksV2", ghosts);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        routeNetworkId = tag.hasUUID("RouteNetworkId") ? tag.getUUID("RouteNetworkId") : null;
        runState = tag.contains("RunState", Tag.TAG_INT)
                ? RunState.fromOrdinal(tag.getInt("RunState"))
                : RunState.STOPPED;

        for (int ch = 0; ch < CHANNEL_COUNT; ch++) {
            pairCounts[ch] = 1;
        }
        if (tag.contains("PairCounts", Tag.TAG_INT_ARRAY)) {
            int[] saved = tag.getIntArray("PairCounts");
            for (int ch = 0; ch < Math.min(CHANNEL_COUNT, saved.length); ch++) {
                pairCounts[ch] = Math.max(1, Math.min(MAX_PAIRS_PER_CHANNEL, saved[ch]));
            }
        }

        for (int i = 0; i < GHOST_LINK_COUNT; i++) {
            ghostLinks.set(i, ItemStack.EMPTY);
        }
        if (tag.contains("GhostLinksV2", Tag.TAG_LIST)) {
            ListTag ghosts = tag.getList("GhostLinksV2", Tag.TAG_COMPOUND);
            for (Tag raw : ghosts) {
                CompoundTag entry = (CompoundTag) raw;
                int slot = entry.getInt("Slot");
                if (slot >= 0 && slot < GHOST_LINK_COUNT && entry.contains("Item", Tag.TAG_COMPOUND)) {
                    ItemStack parsed = ItemStack.parseOptional(registries, entry.getCompound("Item"));
                    ghostLinks.set(slot, parsed.isEmpty() ? ItemStack.EMPTY : parsed.copyWithCount(1));
                }
            }
        } else if (tag.contains("GhostLinks", Tag.TAG_LIST)) {
            // Backwards compatibility: migrate legacy flat 2x6 GhostLinks into pair 0 of each channel
            ListTag legacy = tag.getList("GhostLinks", Tag.TAG_COMPOUND);
            for (Tag raw : legacy) {
                CompoundTag entry = (CompoundTag) raw;
                int oldSlot = entry.getInt("Slot");
                if (oldSlot >= 0 && oldSlot < CHANNEL_COUNT * SLOTS_PER_PAIR && entry.contains("Item", Tag.TAG_COMPOUND)) {
                    int channel = oldSlot / SLOTS_PER_PAIR;
                    int col = oldSlot % SLOTS_PER_PAIR;
                    ItemStack parsed = ItemStack.parseOptional(registries, entry.getCompound("Item"));
                    ghostLinks.set(ghostSlotIndex(channel, 0, col), parsed.isEmpty() ? ItemStack.EMPTY : parsed.copyWithCount(1));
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
        private final int channel;
        private final int pair;

        ChannelTransmitter(int channel, int pair) {
            this.channel = channel;
            this.pair = pair;
        }

        @Override
        public int getTransmittedStrength() {
            return outputStrength[channel];
        }

        @Override
        public void setReceivedStrength(int power) {}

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
            return getChannelKey(channel, pair);
        }

        @Override
        public BlockPos getLocation() {
            return SablePoseHelper.projectBlockPos(level, getBlockPos());
        }
    }
}
