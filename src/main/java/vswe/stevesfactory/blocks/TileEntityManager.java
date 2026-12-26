package vswe.stevesfactory.blocks;

import static vswe.stevesfactory.compat.Compat.ADDONS_HOOKS;
import static vswe.stevesfactory.compat.Compat.HAS_ADDONS;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.MapMaker;
import com.google.common.collect.Table;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import vswe.stevesfactory.Localization;
import vswe.stevesfactory.components.CommandExecutor;
import vswe.stevesfactory.components.ComponentMenu;
import vswe.stevesfactory.components.ComponentMenuContainer;
import vswe.stevesfactory.components.ComponentMenuCraftingPriority;
import vswe.stevesfactory.components.ComponentMenuGroup;
import vswe.stevesfactory.components.ComponentMenuInterval;
import vswe.stevesfactory.components.ComponentMenuStuff;
import vswe.stevesfactory.components.ComponentMenuTarget;
import vswe.stevesfactory.components.ComponentMenuVariable;
import vswe.stevesfactory.components.ComponentType;
import vswe.stevesfactory.components.Connection;
import vswe.stevesfactory.components.ConnectionOption;
import vswe.stevesfactory.components.ConnectionSet;
import vswe.stevesfactory.components.FlowComponent;
import vswe.stevesfactory.components.Point;
import vswe.stevesfactory.components.TriggerHelper;
import vswe.stevesfactory.components.TriggerHelperBUD;
import vswe.stevesfactory.components.TriggerHelperRedstone;
import vswe.stevesfactory.components.Variable;
import vswe.stevesfactory.components.VariableColor;
import vswe.stevesfactory.interfaces.ContainerManager;
import vswe.stevesfactory.interfaces.GuiManager;
import vswe.stevesfactory.interfaces.IInterfaceRenderer;
import vswe.stevesfactory.network.DataBitHelper;
import vswe.stevesfactory.network.DataReader;
import vswe.stevesfactory.network.DataWriter;
import vswe.stevesfactory.network.IComponentNetworkReader;
import vswe.stevesfactory.network.PacketHandler;
import vswe.stevesfactory.settings.Settings;

public class TileEntityManager extends TileEntity implements ITileEntityInterface {

    public static final TriggerHelperRedstone redstoneTrigger = new TriggerHelperRedstone(3, 4);
    public static final TriggerHelperRedstone redstoneCondition = new TriggerHelperRedstone(1, 2);
    public static final TriggerHelperBUD budTrigger = new TriggerHelperBUD();

    public static final int BUTTON_SIZE_W = 14;
    public static final int BUTTON_SIZE_H = 14;
    public static final int BUTTON_SRC_X = 242;
    public static final int BUTTON_SRC_Y = 0;
    public static final int BUTTON_INNER_SIZE_W = 12;
    public static final int BUTTON_INNER_SIZE_H = 12;
    public static final int BUTTON_INNER_SRC_X = 230;
    public static final int BUTTON_INNER_SRC_Y = 0;
    private List<FlowComponent> items;
    private Connection currentlyConnecting;
    public List<Button> buttons;
    public boolean justSentServerComponentRemovalPacket;
    private List<FlowComponent> zLevelRenderingList;
    private Variable[] variables;
    private FlowComponent selectedComponent;
    @SideOnly(Side.CLIENT)
    public IInterfaceRenderer specialRenderer;

    public TileEntityManager() {
        items = new ArrayList<FlowComponent>();
        zLevelRenderingList = new ArrayList<FlowComponent>();
        buttons = new ArrayList<Button>();
        removedIds = new ArrayList<Integer>();
        variables = new Variable[VariableColor.values().length];
        for (int i = 0; i < variables.length; i++) {
            variables[i] = new Variable(i);
        }

        for (int i = 0; i < ComponentType.values().length; i++) {
            buttons.add(new ButtonCreate(ComponentType.values()[i]));
        }

        buttons.add(new Button(Localization.DELETE_COMMAND) {

            @Override
            protected void onClick(DataReader dr) {
                int idToRemove = dr.readComponentId();
                removeFlowComponent(idToRemove);
            }

            @Override
            public boolean onClick(DataWriter dw) {
                justSentServerComponentRemovalPacket = true;
                for (FlowComponent item : items) {
                    if (item.isBeingMoved()) {
                        dw.writeComponentId(self, item.getId());
                        return true;
                    }
                }
                return false;
            }

            @Override
            public boolean activateOnRelease() {
                return true;
            }
        });

        if (HAS_ADDONS) {
            ADDONS_HOOKS.addCopyButton(this);
        }

        buttons.add(new Button(Localization.PREFERENCES) {

            @Override
            protected void onClick(DataReader dr) {

            }

            @Override
            public boolean onClick(DataWriter dw) {
                Settings.openMenu(self);
                return false;
            }
        });

        buttons.add(new Button(Localization.EXIT_GROUP) {

            @Override
            protected void onClick(DataReader dr) {
                int id = dr.readComponentId();
                FlowComponent component = items.get(id);
                boolean moveCluster = dr.readBoolean();
                if (component.getParent() != null) {
                    ComponentMenuGroup.moveComponents(component, component.getParent().getParent(), moveCluster);
                }
            }

            @Override
            public boolean onClick(DataWriter dw) {
                for (FlowComponent item : items) {
                    if (item.isBeingMoved()) {
                        // For the server only
                        justSentServerComponentRemovalPacket = true;
                        dw.writeComponentId(self, item.getId());
                        dw.writeBoolean(GuiScreen.isShiftKeyDown());
                        item.resetPosition();
                        return true;
                    }
                }

                // Client only
                selectedComponent = selectedComponent.getParent();
                return false;
            }

            @Override
            public boolean isVisible() {
                return !worldObj.isRemote || selectedComponent != null;
            }

            @Override
            public boolean activateOnRelease() {
                for (FlowComponent item : items) {
                    if (item.isBeingMoved()) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public String getMouseOver() {
                for (FlowComponent item : items) {
                    if (item.isBeingMoved()) {
                        return Localization.EXIT_GROUP_DROP.toString();
                    }
                }
                return super.getMouseOver();
            }
        });
    }

    private List<Integer> removedIds;

    public void removeFlowComponent(int idToRemove, List<FlowComponent> items) {
        for (int i = items.size() - 1; i >= 0; i--) {
            FlowComponent component = items.get(i);
            if (i == idToRemove) {
                component.setParent(null); // unlink it
                component.clearConnections();
                items.remove(i);
            } else {
                component.updateConnectionIdsAtRemoval(idToRemove);
            }
        }

        if (selectedComponent != null && selectedComponent.getId() == idToRemove) {
            selectedComponent = null;
        }

        // do this afterwards so the new ids won't mess anything up
        for (int i = idToRemove; i < items.size(); i++) {
            items.get(i).decreaseId();
        }
    }

    public void removeFlowComponent(int idToRemove) {
        removeFlowComponent(idToRemove, items);
        if (!worldObj.isRemote) {
            removedIds.add(idToRemove);
        } else {
            for (int i = 0; i < zLevelRenderingList.size(); i++) {
                if (zLevelRenderingList.get(i).getId() == idToRemove) {
                    zLevelRenderingList.remove(i);
                    break;
                }
            }
        }
        updateVariables();
    }

    public List<FlowComponent> getFlowItems() {
        return items;
    }

    public List<FlowComponent> getZLevelRenderingList() {
        return zLevelRenderingList;
    }

    List<ConnectionBlock> inventories = new ArrayList<ConnectionBlock>();

    public List<ConnectionBlock> getConnectedInventories() {
        return inventories;
    }

    public static final int MAX_CABLE_LENGTH = 128;
    public static final int MAX_COMPONENT_AMOUNT = 511;
    public static final int MAX_CONNECTED_INVENTORIES = 1023;

    private boolean firstInventoryUpdate = true;
    private boolean firstCommandExecution = true;
    private boolean firstUpdate = true;
    private final Set<ChunkCoordIntPair> unloadedConnections = new HashSet<ChunkCoordIntPair>();
    private List<WorldCoordinate> connectedCables;
    private List<ConnectionBlock> pendingConnections;
    // A listener can outlive several managers at the same position. Only the last one knows the saved slot order.
    private static final Map<World, Map<WorldCoordinate, TileEntityManager>> managersByPosition = new WeakHashMap<>();
    private boolean superseded;
    private final BitSet checkedListeners = new BitSet();

    public void updateInventories() {
        updateInventories(true);
    }

    private boolean updateInventories(boolean loadChunks) {
        unloadedConnections.clear();
        boolean limitless = Settings.isLimitless(this);
        WorldCoordinate[] oldCoordinates = new WorldCoordinate[inventories.size()];
        for (int i = 0; i < oldCoordinates.length; i++) {
            TileEntity inventory = inventories.get(i).getTileEntity();
            oldCoordinates[i] = new WorldCoordinate(inventory.xCoord, inventory.yCoord, inventory.zCoord);
            oldCoordinates[i].setTileEntity(inventory);
        }

        Set<WorldCoordinate> visited = new HashSet<WorldCoordinate>();
        List<WorldCoordinate> cables = new ArrayList<WorldCoordinate>();
        List<ConnectionBlock> connected = new ArrayList<ConnectionBlock>();
        Queue<WorldCoordinate> queue = new PriorityQueue<WorldCoordinate>();
        WorldCoordinate start = new WorldCoordinate(xCoord, yCoord, zCoord, 0);
        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty()) {
            WorldCoordinate element = queue.poll();

            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        if (Math.abs(x) + Math.abs(y) + Math.abs(z) == 1) {
                            WorldCoordinate target = new WorldCoordinate(
                                    element.getX() + x,
                                    element.getY() + y,
                                    element.getZ() + z,
                                    element.getDepth() + 1);

                            if (visited.add(target) && (limitless || connected.size() < MAX_CONNECTED_INVENTORIES)) {
                                if (!loadChunks && !worldObj.blockExists(target.getX(), 0, target.getZ())) {
                                    unloadedConnections
                                            .add(new ChunkCoordIntPair(target.getX() >> 4, target.getZ() >> 4));
                                    continue;
                                }
                                TileEntity te = worldObj.getTileEntity(target.getX(), target.getY(), target.getZ());

                                if (te instanceof TileEntityCluster) {

                                    for (TileEntityClusterElement tileEntityClusterElement : ((TileEntityCluster) te)
                                            .getElements()) {
                                        ((TileEntityCluster) te).setWorldObject(tileEntityClusterElement);
                                        addInventory(connected, tileEntityClusterElement, target);
                                    }
                                } else {
                                    addInventory(connected, te, target);
                                }

                                if ((limitless || element.getDepth() < MAX_CABLE_LENGTH)
                                        && ModBlocks.blockCable.isCable(
                                                worldObj.getBlock(target.getX(), target.getY(), target.getZ()),
                                                worldObj.getBlockMetadata(
                                                        target.getX(),
                                                        target.getY(),
                                                        target.getZ()))) {
                                    cables.add(target);
                                    queue.add(target);
                                }
                            }
                        }

                    }
                }
            }

        }

        if (pendingConnections != null) {
            for (ConnectionBlock connection : pendingConnections) {
                if (connection.getTileEntity() instanceof ISystemListener) {
                    ((ISystemListener) connection.getTileEntity()).removed(this);
                }
            }
        }

        // A partial scan can register listeners, but must not renumber the saved selections.
        pendingConnections = unloadedConnections.isEmpty() ? null : connected;
        TileEntityManager previous = this;
        if (firstInventoryUpdate && !worldObj.isRemote && isLoaded() && !isOutdated()) {
            // The new manager can tick before the previous one receives onChunkUnload.
            previous = managersByPosition.computeIfAbsent(worldObj, world -> new MapMaker().weakValues().makeMap())
                    .put(start, this);
            if (previous != null && previous != this) {
                previous.superseded = true;
            }
        }
        if (pendingConnections != null && previous != null && !previous.firstInventoryUpdate && !previous.isInvalid()) {
            restoreInventoryOrder(previous);
        }
        for (ConnectionBlock connection : connected) {
            if (connection.getTileEntity() instanceof ISystemListener) {
                ((ISystemListener) connection.getTileEntity()).added(this);
            }
        }
        if (pendingConnections != null) {
            return false;
        }

        connectedCables = cables;
        inventories.clear();
        inventories.addAll(connected);
        checkedListeners.clear();
        usingUnlimitedInventories = inventories.size() > MAX_CONNECTED_INVENTORIES || !inventories.isEmpty()
                && inventories.get(inventories.size() - 1).getCableDistance() >= MAX_CABLE_LENGTH;

        if (!firstInventoryUpdate) {
            for (WorldCoordinate oldCoordinate : oldCoordinates) {
                if (oldCoordinate.getTileEntity() instanceof ISystemListener) {
                    boolean found = false;
                    for (ConnectionBlock inventory : inventories) {
                        if (oldCoordinate.getX() == inventory.getTileEntity().xCoord
                                && oldCoordinate.getY() == inventory.getTileEntity().yCoord
                                && oldCoordinate.getZ() == inventory.getTileEntity().zCoord) {
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        ((ISystemListener) oldCoordinate.getTileEntity()).removed(this);
                    }
                }
            }

            if (!worldObj.isRemote) {
                updateInventorySelection(oldCoordinates);
            } else {
                for (FlowComponent item : items) {
                    item.setInventoryListDirty(true);
                }
            }
        }

        firstInventoryUpdate = false;
        return true;
    }

    private void addInventory(List<ConnectionBlock> connected, TileEntity te, WorldCoordinate target) {
        ConnectionBlock connection = new ConnectionBlock(te, target.getDepth());
        boolean isValidConnection = false;

        for (ConnectionBlockType connectionBlockType : ConnectionBlockType.values()) {
            if (connectionBlockType.isInstance(connection.getTileEntity())) {
                isValidConnection = true;
                connection.addType(connectionBlockType);
            }
        }

        if (isValidConnection) {
            connection.setId(variables.length + connected.size());
            connected.add(connection);
        }
    }

    private void updateInventorySelection(WorldCoordinate[] oldCoordinates) {
        for (FlowComponent item : items) {
            for (ComponentMenu menu : item.getMenus()) {
                if (menu instanceof ComponentMenuContainer) {
                    ComponentMenuContainer menuInventory = (ComponentMenuContainer) menu;

                    List<Integer> oldSelection = menuInventory.getSelectedInventories();
                    menuInventory.setSelectedInventories(getNewSelection(oldCoordinates, oldSelection, true));
                }
            }

        }

        for (Variable variable : variables) {
            variable.setContainers(getNewSelection(oldCoordinates, variable.getContainers(), false));
        }
    }

    private List<Integer> getNewSelection(WorldCoordinate[] oldCoordinates, List<Integer> oldSelection,
            boolean hasVariables) {

        List<Integer> newSelection = new ArrayList<Integer>();

        for (int i = 0; i < oldSelection.size(); i++) {
            int selection = oldSelection.get(i);
            if (hasVariables && selection >= 0 && selection < 16) {
                newSelection.add(selection);
            } else {
                if (hasVariables) {
                    selection -= variables.length;
                }

                if (selection >= 0 && selection < oldCoordinates.length) {
                    WorldCoordinate coordinate = oldCoordinates[selection];

                    for (int j = 0; j < inventories.size(); j++) {
                        TileEntity inventory = inventories.get(j).getTileEntity();
                        if (coordinate.getX() == inventory.xCoord && coordinate.getY() == inventory.yCoord
                                && coordinate.getZ() == inventory.zCoord
                                && inventory.getClass().equals(coordinate.getTileEntity().getClass())) {
                            int id = j + (hasVariables ? variables.length : 0);
                            if (!newSelection.contains(id)) {
                                newSelection.add(id);
                            }

                            break;
                        }
                    }

                }
            }
        }

        return newSelection;
    }

    public Connection getCurrentlyConnecting() {
        return currentlyConnecting;
    }

    public void setCurrentlyConnecting(Connection currentlyConnecting) {
        this.currentlyConnecting = currentlyConnecting;
    }

    private int timer = 0;

    @Override
    public void updateEntity() {
        justSentServerComponentRemovalPacket = false;
        if (!worldObj.isRemote) {

            if (HAS_ADDONS) ADDONS_HOOKS.tickTriggers(this);

            timer++;

            // these also react between intervals, so their blocks have to know this manager
            if (firstUpdate || timer >= 20) {
                refreshListeners();
                firstUpdate = false;
            }

            if (timer >= 20) {
                timer = 0;

                for (FlowComponent item : items) {

                    if (item.getType() == ComponentType.TRIGGER) {
                        ComponentMenuInterval componentMenuInterval = (ComponentMenuInterval) item.getMenus()
                                .get(TriggerHelper.TRIGGER_INTERVAL_ID);
                        int interval = componentMenuInterval.getInterval();
                        if (interval == 0) {
                            continue;
                        }
                        item.setCurrentInterval(item.getCurrentInterval() + 1);
                        if (item.getCurrentInterval() >= interval) {
                            item.setCurrentInterval(0);

                            EnumSet<ConnectionOption> valid = EnumSet.of(ConnectionOption.INTERVAL);
                            if (item.getConnectionSet() == ConnectionSet.REDSTONE) {
                                updateFirst();
                                redstoneTrigger.onTrigger(item, valid);
                            } else if (item.getConnectionSet() == ConnectionSet.BUD) {
                                updateFirst();
                                budTrigger.onTrigger(item, valid);
                            }
                            activateTrigger(item, valid);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        // connect again if this manager is loaded again
        firstUpdate = true;
        unloadedConnections.clear();
    }

    public void updateFirst() {
        if (firstCommandExecution) {
            updateInventories();
            updateVariables();

            firstCommandExecution = false;
        }
    }

    private boolean isLoaded() {
        return worldObj.blockExists(xCoord, yCoord, zCoord);
    }

    /**
     * Whether this manager was removed or the world has something else at its position.
     */
    boolean isOutdated() {
        return superseded || isInvalid() || isLoaded() && worldObj.getTileEntity(xCoord, yCoord, zCoord) != this;
    }

    void register(List<TileEntityManager> managers) {
        for (int i = managers.size() - 1; i >= 0; i--) {
            TileEntityManager previous = managers.get(i);
            if (previous == this) {
                return;
            }
            if (previous.xCoord == xCoord && previous.yCoord == yCoord && previous.zCoord == zCoord) {
                managers.remove(i);
            }
        }
        managers.add(this);
    }

    /** Equally distant blocks can be visited in a different order when only part of the network is loaded. */
    private void restoreInventoryOrder(TileEntityManager previous) {
        Table<Class<?>, WorldCoordinate, ConnectionBlock> current = HashBasedTable.create();
        for (ConnectionBlock connection : pendingConnections) {
            TileEntity tile = connection.getTileEntity();
            WorldCoordinate position = new WorldCoordinate(tile.xCoord, tile.yCoord, tile.zCoord);
            if (current.put(tile.getClass(), position, connection) != null) {
                return;
            }
        }

        List<ConnectionBlock> restored = new ArrayList<ConnectionBlock>(previous.inventories.size());
        List<ISystemListener> remoteListeners = new ArrayList<ISystemListener>();
        Boolean intactCables = null;
        for (ConnectionBlock connection : previous.inventories) {
            TileEntity tile = connection.getTileEntity();
            WorldCoordinate position = new WorldCoordinate(tile.xCoord, tile.yCoord, tile.zCoord);
            ConnectionBlock loaded = current.remove(tile.getClass(), position);
            if (loaded == null) {
                if (intactCables == null) {
                    intactCables = previous.hasIntactLoadedCables();
                }
                if (intactCables) {
                    if (!worldObj.blockExists(tile.xCoord, tile.yCoord, tile.zCoord)) {
                        restored.add(new ConnectionBlock(connection));
                        continue;
                    }
                    loaded = connection.currentCopy();
                    if (loaded != null) {
                        if (loaded.getTileEntity() instanceof ISystemListener) {
                            remoteListeners.add((ISystemListener) loaded.getTileEntity());
                        }
                        restored.add(loaded);
                        continue;
                    }
                }
                if (!intactCables || previous == this) {
                    // Keep the id reserved across reloads while the disconnected block is unavailable to commands.
                    loaded = new ConnectionBlock(tile, connection.getCableDistance());
                    if (tile instanceof ISystemListener) {
                        ((ISystemListener) tile).removed(this);
                    }
                } else {
                    return;
                }
            }
            ConnectionBlock slot = new ConnectionBlock(loaded);
            slot.setId(connection.getId());
            restored.add(slot);
        }
        if (previous != this && !current.isEmpty()) {
            return;
        }

        inventories.clear();
        inventories.addAll(restored);
        checkedListeners.clear();
        connectedCables = previous.connectedCables;
        usingUnlimitedInventories = previous.usingUnlimitedInventories;
        firstInventoryUpdate = false;
        for (ISystemListener listener : remoteListeners) {
            listener.added(this);
        }
    }

    /** A surviving listener may be on the far side of an unloaded cable segment. */
    private boolean hasIntactLoadedCables() {
        for (WorldCoordinate cable : connectedCables) {
            int x = cable.getX();
            int y = cable.getY();
            int z = cable.getZ();
            if (!worldObj.blockExists(x, y, z)) {
                continue;
            }
            if (!ModBlocks.blockCable.isCable(worldObj.getBlock(x, y, z), worldObj.getBlockMetadata(x, y, z))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Removes outdated managers from the list and connects the managers that are at their positions now.
     *
     * @return a copy of the updated list
     */
    static List<TileEntityManager> getCurrentManagers(List<TileEntityManager> managerList, ConnectionSet trigger) {
        for (TileEntityManager manager : new ArrayList<TileEntityManager>(managerList)) {
            if (manager.isOutdated()) {
                TileEntity current = manager.isLoaded()
                        ? manager.worldObj.getTileEntity(manager.xCoord, manager.yCoord, manager.zCoord)
                        : null;
                if (current instanceof TileEntityManager && ((TileEntityManager) current).hasTrigger(trigger)) {
                    ((TileEntityManager) current).connectTriggers();
                }
                managerList.remove(manager);
            } else if (manager.pendingConnections != null) {
                manager.connectTriggers();
            }
        }
        return new ArrayList<TileEntityManager>(managerList);
    }

    private boolean hasTrigger(ConnectionSet connectionSet) {
        for (FlowComponent item : items) {
            if (item.getType() == ComponentType.TRIGGER && item.getConnectionSet() == connectionSet) {
                return true;
            }
        }
        return false;
    }

    private void refreshListeners() {
        if (!hasTrigger(ConnectionSet.REDSTONE) && !hasTrigger(ConnectionSet.BUD)) {
            return;
        }
        connectTriggers();
        if (pendingConnections != null && firstInventoryUpdate) {
            for (ConnectionBlock inventory : pendingConnections) {
                inventory.refreshListener(this);
            }
            return;
        }

        checkedListeners.clear();
        for (FlowComponent item : items) {
            if (item.getType() == ComponentType.TRIGGER && (item.getConnectionSet() == ConnectionSet.REDSTONE
                    || item.getConnectionSet() == ConnectionSet.BUD)) {
                refreshSelected(item);
                if (checkedListeners.nextClearBit(0) >= inventories.size()) {
                    break;
                }
            }
        }
    }

    private void connectTriggers() {
        if ((!firstUpdate && !firstInventoryUpdate && unloadedConnections.isEmpty()) || !isLoaded() || isOutdated()) {
            return;
        }

        if (!unloadedConnections.isEmpty() && !hasReturningChunk()) {
            return;
        }

        firstUpdate = false;
        if (updateInventories(false)) {
            updateVariables();
        }
    }

    private boolean hasReturningChunk() {
        for (ChunkCoordIntPair chunk : unloadedConnections) {
            if (worldObj.blockExists(chunk.chunkXPos << 4, 0, chunk.chunkZPos << 4)) {
                return true;
            }
        }
        return false;
    }

    private void refreshTrigger(int index) {
        if (index < 0 || index >= inventories.size() || checkedListeners.get(index)) {
            return;
        }
        checkedListeners.set(index);
        inventories.get(index).refreshListener(this);
    }

    private void refreshSelected(FlowComponent item) {
        int menuIndex = item.getConnectionSet() == ConnectionSet.REDSTONE ? 0 : 1;
        ComponentMenuContainer menu = (ComponentMenuContainer) item.getMenus().get(menuIndex);
        for (int id : menu.getSelectedInventories()) {
            if (id >= 0 && id < variables.length) {
                for (int inventory : variables[id].getContainers()) {
                    refreshTrigger(inventory);
                }
            } else {
                refreshTrigger(id - variables.length);
            }
        }
    }

    public void activateTrigger(FlowComponent component, EnumSet<ConnectionOption> validTriggerOutputs) {
        if (isOutdated()) {
            return;
        }

        if (isLoaded()) {
            // Notifications may use the previous order while the first scheduled command still needs a full scan.
            if ((firstInventoryUpdate && pendingConnections == null)
                    || validTriggerOutputs.contains(ConnectionOption.INTERVAL)
                    || (component.getConnectionSet() != ConnectionSet.REDSTONE
                            && component.getConnectionSet() != ConnectionSet.BUD)) {
                updateFirst();
            }
            for (ConnectionBlock inventory : inventories) {
                if (inventory.isOutdated()) {
                    if (pendingConnections != null) {
                        inventory.refreshConnection(this);
                    } else {
                        updateInventories();
                        break;
                    }
                }
            }
        }

        if (HAS_ADDONS) ADDONS_HOOKS.executeTriggerCommand(this, component, validTriggerOutputs);
        else new CommandExecutor(this).executeTriggerCommand(component, validTriggerOutputs);
        // The flow may have changed the network before the next trigger is evaluated.
        checkedListeners.clear();
    }

    public void triggerRedstone(TileEntityInput inputTrigger) {
        checkedListeners.clear();
        for (FlowComponent item : items) {
            if (item.getType() == ComponentType.TRIGGER && item.getConnectionSet() == ConnectionSet.REDSTONE) {
                refreshSelected(item);
                redstoneTrigger.onRedstoneTrigger(item, inputTrigger);
            }
        }
    }

    public void triggerChat() {
        for (FlowComponent item : items) {
            if (item.getType() == ComponentType.TRIGGER && item.getConnectionSet() == ConnectionSet.CHAT) {
                activateTrigger(item, EnumSet.allOf(ConnectionOption.class));
            }
        }
    }

    public void readGenericData(DataReader dr) {
        if (worldObj.isRemote) {
            if (dr.readBoolean()) {
                updateInventories();
            } else {
                removeFlowComponent(dr.readComponentId());
            }
        } else {
            int buttonId = dr.readData(DataBitHelper.GUI_BUTTON_ID);
            if (buttonId >= 0 && buttonId < buttons.size()) {
                Button button = buttons.get(buttonId);
                if (button.isVisible()) {
                    button.onClick(dr);
                }
            }
        }
    }

    private TileEntityManager self = this;

    public List<Integer> getRemovedIds() {
        return removedIds;
    }

    @Override
    public Container getContainer(TileEntity te, InventoryPlayer inv) {
        return new ContainerManager((TileEntityManager) te, inv);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public GuiScreen getGui(TileEntity te, InventoryPlayer inv) {
        if (HAS_ADDONS) return ADDONS_HOOKS.getGui(te, inv);
        return new GuiManager((TileEntityManager) te, inv);
    }

    @Override
    public void readAllData(DataReader dr, EntityPlayer player) {
        updateInventories();
        int flowControlCount = dr.readComponentId();
        getFlowItems().clear();
        getZLevelRenderingList().clear();
        for (int i = 0; i < flowControlCount; i++) {
            readAllComponentData(dr);
        }
        for (FlowComponent item : items) {
            item.linkParentAfterLoad();
        }

        if (Settings.isAutoCloseGroup()) {
            selectedComponent = null;
        } else {
            while (selectedComponent != null && !findNewSelectedComponent(selectedComponent.getId())) {
                selectedComponent = selectedComponent.getParent();
            }
        }
    }

    private boolean findNewSelectedComponent(int id) {
        for (FlowComponent item : items) {
            if (item.getId() == id) {
                selectedComponent = item;
                return true;
            }
        }

        return false;
    }

    private void readAllComponentData(DataReader dr) {
        int x = dr.readData(DataBitHelper.FLOW_CONTROL_X);
        int y = dr.readData(DataBitHelper.FLOW_CONTROL_Y);
        int id = dr.readData(DataBitHelper.FLOW_CONTROL_TYPE_ID);

        FlowComponent flowComponent = new FlowComponent(this, x, y, ComponentType.getTypeFromId(id));
        flowComponent.setComponentName(dr.readString(DataBitHelper.NAME_LENGTH));

        boolean hasParent = dr.readBoolean();
        if (hasParent) {
            flowComponent.setParentLoadId(dr.readComponentId());
        } else {
            flowComponent.setParentLoadId(-1);
        }

        for (ComponentMenu menu : flowComponent.getMenus()) {
            menu.readData(dr);
        }

        flowComponent.clearConnections();
        for (int i = 0; i < flowComponent.getConnectionSet().getConnections().length; i++) {
            boolean hasConnection = dr.readBoolean();

            if (hasConnection) {
                Connection connection = new Connection(dr.readComponentId(), dr.readData(DataBitHelper.CONNECTION_ID));
                flowComponent.setConnection(i, connection);

                int length = dr.readData(DataBitHelper.NODE_ID);
                for (int j = 0; j < length; j++) {
                    connection.getNodes().add(
                            new Point(
                                    dr.readData(DataBitHelper.FLOW_CONTROL_X),
                                    dr.readData(DataBitHelper.FLOW_CONTROL_Y)));
                }
            }
        }

        getFlowItems().add(flowComponent);
        getZLevelRenderingList().add(0, flowComponent);

        updateVariables();
    }

    private boolean usingUnlimitedInventories;

    private boolean isUsingUnlimitedStuff() {
        return items.size() > MAX_COMPONENT_AMOUNT || usingUnlimitedInventories;
    }

    @Override
    public void readUpdatedData(DataReader dr, EntityPlayer player) {
        if (!worldObj.isRemote && dr.readBoolean()) {
            boolean val = dr.readBoolean();
            if ((val || !isUsingUnlimitedStuff()) && player.capabilities.isCreativeMode) {
                Settings.setLimitless(this, val);
            }
            // TODO use ids for different actions
            /*
             * System.out.println("ACTION"); for (FlowComponent item : items) { item.adjustEverythingToGridRaw(); } for
             * (FlowComponent item : items) { item.adjustEverythingToGridFine(); }
             */
            return;
        }

        boolean isNew = worldObj.isRemote && dr.readBoolean();
        if (isNew) {
            readAllComponentData(dr);
            items.get(items.size() - 1).linkParentAfterLoad();
        } else {
            boolean isSpecificComponent = dr.readBoolean();
            if (isSpecificComponent) {

                IComponentNetworkReader nr = getNetworkReaderForComponentPacket(dr, this);

                if (nr != null) {
                    nr.readNetworkComponent(dr);
                }
            } else {
                readGenericData(dr);
            }
        }
    }

    @Override
    public void writeAllData(DataWriter dw) {
        dw.writeComponentId(this, getFlowItems().size());
        for (FlowComponent flowComponent : getFlowItems()) {
            PacketHandler.writeAllComponentData(dw, flowComponent);
        }
    }

    private IComponentNetworkReader getNetworkReaderForComponentPacket(DataReader dr, TileEntityManager jam) {

        int componentId = dr.readComponentId();
        if (componentId >= 0 && componentId < jam.getFlowItems().size()) {
            FlowComponent component = jam.getFlowItems().get(componentId);

            if (dr.readBoolean()) {
                int menuId = dr.readData(DataBitHelper.FLOW_CONTROL_MENU_COUNT);
                if (menuId >= 0 && menuId < component.getMenus().size()) {
                    return component.getMenus().get(menuId);
                }
            } else {
                return component;
            }
        }

        return null;
    }

    public Variable[] getVariables() {
        return variables;
    }

    public void updateVariables() {
        for (Variable variable : variables) {
            variable.setDeclaration(null);
        }

        for (FlowComponent item : items) {
            if (item.getType() == ComponentType.VARIABLE && item.getConnectionSet() == ConnectionSet.EMPTY) {
                int selectedVariable = ((ComponentMenuVariable) item.getMenus().get(0)).getSelectedVariable();
                variables[selectedVariable].setDeclaration(item);
            }
        }
    }

    public void triggerBUD(TileEntityBUD tileEntityBUD) {
        checkedListeners.clear();
        for (FlowComponent item : items) {
            if (item.getType() == ComponentType.TRIGGER && item.getConnectionSet() == ConnectionSet.BUD) {
                refreshSelected(item);
                budTrigger.triggerBUD(item, tileEntityBUD);
            }
        }
    }

    public FlowComponent getSelectedComponent() {
        return selectedComponent;
    }

    public void setSelectedComponent(FlowComponent selectedComponent) {
        this.selectedComponent = selectedComponent;
    }

    public abstract class Button {

        private int x;
        private int y;
        private Localization mouseOver;

        protected Button(Localization mouseOver) {
            int id = buttons.size();
            this.x = 5 + (id / 13) * 18;
            this.y = 5 + (id % 13) * 18;
            this.mouseOver = mouseOver;
        }

        protected abstract void onClick(DataReader dr);

        public abstract boolean onClick(DataWriter dw);

        public int getX() {
            return x;
        }

        public int getY() {
            return y;
        }

        public String getMouseOver() {
            return mouseOver.toString();
        }

        public boolean activateOnRelease() {
            return false;
        }

        public boolean isVisible() {
            return true;
        }
    }

    private class ButtonCreate extends Button {

        private ComponentType type;

        protected ButtonCreate(ComponentType type) {
            super(type.getLongUnLocalizedName());

            this.type = type;
        }

        @Override
        protected void onClick(DataReader dr) {
            if (Settings.isLimitless(self) || getFlowItems().size() < MAX_COMPONENT_AMOUNT) {
                FlowComponent component = new FlowComponent(self, 50, 50, type);

                boolean hasParent = dr.readBoolean();
                if (hasParent) {
                    component.setParent(items.get(dr.readComponentId()));
                }

                boolean autoSide = dr.readBoolean();
                boolean autoBlackList = dr.readBoolean();
                boolean moveFirst = dr.readBoolean();
                boolean isInput = type == ComponentType.INPUT || type == ComponentType.LIQUID_INPUT;
                boolean isOutput = type == ComponentType.OUTPUT || type == ComponentType.LIQUID_OUTPUT;
                if (autoSide) {
                    for (ComponentMenu componentMenu : component.getMenus()) {
                        if (componentMenu instanceof ComponentMenuTarget) {
                            ((ComponentMenuTarget) componentMenu).setActive(isOutput ? 1 : 0);
                        }
                    }
                }
                if (autoBlackList && isInput) {
                    for (ComponentMenu componentMenu : component.getMenus()) {
                        if (componentMenu instanceof ComponentMenuStuff) {
                            ((ComponentMenuStuff) componentMenu).setBlackList();
                        }
                    }
                }
                if (type == ComponentType.AUTO_CRAFTING) {
                    for (ComponentMenu componentMenu : component.getMenus()) {
                        if (componentMenu instanceof ComponentMenuCraftingPriority) {
                            ((ComponentMenuCraftingPriority) componentMenu).setPrioritizeCrafting(!moveFirst);
                        }
                    }
                }

                getFlowItems().add(component);
            }
        }

        @Override
        public boolean onClick(DataWriter dw) {
            if (selectedComponent != null) {
                dw.writeBoolean(true);
                dw.writeComponentId(self, selectedComponent.getId());
            } else {
                dw.writeBoolean(false);
            }

            // these are written for all different types, that's because the type itself doesn't really know what menus
            // it will use, this will create a super tiny overhead (each setting is a bit) and could be eliminated with
            // some semi-ugly code, I decided this approach was fine
            dw.writeBoolean(Settings.isAutoSide());
            dw.writeBoolean(Settings.isAutoBlacklist());
            dw.writeBoolean(Settings.isPriorityMoveFirst());

            return true;
        }

        @Override
        public String getMouseOver() {
            if (!Settings.isLimitless(self) && getFlowItems().size() == MAX_COMPONENT_AMOUNT) {
                return Localization.MAXIMUM_COMPONENT_ERROR.toString();
            } else {
                return Localization.CREATE_COMMAND.toString() + " " + super.getMouseOver();
            }
        }
    }

    private static final String NBT_TIMER = "Timer";
    private static final String NBT_COMPONENTS = "Components";
    private static final String NBT_VARIABLES = "Variables";

    @Override
    public void readFromNBT(NBTTagCompound nbtTagCompound) {
        super.readFromNBT(nbtTagCompound);

        readContentFromNBT(nbtTagCompound, false);
    }

    @Override
    public void writeToNBT(NBTTagCompound nbtTagCompound) {
        super.writeToNBT(nbtTagCompound);

        writeContentToNBT(nbtTagCompound, false);
    }

    public void readContentFromNBT(NBTTagCompound nbtTagCompound, boolean pickup) {
        int version = nbtTagCompound.getByte(ModBlocks.NBT_PROTOCOL_VERSION);

        timer = nbtTagCompound.getByte(NBT_TIMER);

        NBTTagList components = nbtTagCompound.getTagList(NBT_COMPONENTS, 10);
        for (int i = 0; i < components.tagCount(); i++) {
            NBTTagCompound component = components.getCompoundTagAt(i);

            items.add(FlowComponent.readFromNBT(this, component, version, pickup));
        }

        if (version == 8) {
            for (FlowComponent item : items) {
                for (int i = 0; i < item.getConnectionSet().getConnections().length; i++) {
                    Connection connection = item.getConnection(i);
                    if (connection != null) {
                        if (connection.getComponentId() < 0 || connection.getComponentId() >= items.size()) {
                            item.setConnection(i, null);
                        } else {
                            FlowComponent otherItem = getFlowItems().get(connection.getComponentId());
                            Connection otherConnection = otherItem.getConnection(connection.getConnectionId());
                            if (otherConnection == null || otherConnection.getComponentId() < 0
                                    || otherConnection.getComponentId() >= items.size()) {
                                otherItem.setConnection(connection.getConnectionId(), new Connection(item.getId(), i));
                            }
                        }
                    }
                }
            }
        }

        for (FlowComponent item : items) {
            item.removeInvalidConnections();
            item.linkParentAfterLoad();
        }

        NBTTagList variablesTag = nbtTagCompound.getTagList(NBT_VARIABLES, 10);
        for (int i = 0; i < variablesTag.tagCount(); i++) {
            NBTTagCompound variableTag = variablesTag.getCompoundTagAt(i);
            variables[i].readFromNBT(variableTag);
        }

        updateVariables();
    }

    public void writeContentToNBT(NBTTagCompound nbtTagCompound, boolean pickup) {
        nbtTagCompound.setByte(ModBlocks.NBT_PROTOCOL_VERSION, ModBlocks.NBT_CURRENT_PROTOCOL_VERSION);

        nbtTagCompound.setByte(NBT_TIMER, (byte) timer);

        NBTTagList components = new NBTTagList();
        for (FlowComponent item : items) {
            NBTTagCompound component = new NBTTagCompound();
            item.writeToNBT(component, pickup);
            components.appendTag(component);
        }
        nbtTagCompound.setTag(NBT_COMPONENTS, components);

        NBTTagList variablesTag = new NBTTagList();
        for (Variable variable : variables) {
            NBTTagCompound variableTag = new NBTTagCompound();
            variable.writeToNBT(variableTag);
            variablesTag.appendTag(variableTag);
        }
        nbtTagCompound.setTag(NBT_VARIABLES, variablesTag);
    }

}
