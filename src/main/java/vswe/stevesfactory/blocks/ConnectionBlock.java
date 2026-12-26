package vswe.stevesfactory.blocks;

import static vswe.stevesfactory.compat.Compat.ADDONS_HOOKS;
import static vswe.stevesfactory.compat.Compat.HAS_ADDONS;

import java.util.EnumSet;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.tileentity.TileEntity;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import vswe.stevesfactory.Localization;
import vswe.stevesfactory.components.ComponentMenuContainer;
import vswe.stevesfactory.components.IContainerSelection;
import vswe.stevesfactory.components.Variable;
import vswe.stevesfactory.interfaces.GuiManager;

public class ConnectionBlock implements IContainerSelection {

    private TileEntity tileEntity;
    private EnumSet<ConnectionBlockType> types;
    private int id;
    private int cableDistance;

    public ConnectionBlock(TileEntity tileEntity, int cableDistance) {
        this.tileEntity = tileEntity;
        types = EnumSet.noneOf(ConnectionBlockType.class);
        this.cableDistance = cableDistance;
    }

    ConnectionBlock(ConnectionBlock source) {
        this(source.tileEntity, source.cableDistance);
        types.addAll(source.types);
        id = source.id;
    }

    public void addType(ConnectionBlockType type) {
        types.add(type);
    }

    public static boolean isOfType(EnumSet<ConnectionBlockType> types, ConnectionBlockType type) {
        return type == null || types.contains(type)
                || (type == ConnectionBlockType.NODE && (types.contains(ConnectionBlockType.RECEIVER)
                        || types.contains(ConnectionBlockType.EMITTER)));
    }

    /**
     * Whether a command can use this block as the given type. No type only selects the block, while receivers, nodes
     * and block detectors only read their stored state. Every other type needs the tile entity to be available.
     */
    public boolean isOfType(ConnectionBlockType type) {
        return isOfType(this.types, type) && (type == null || type == ConnectionBlockType.RECEIVER
                || type == ConnectionBlockType.NODE
                || type == ConnectionBlockType.BUD
                || isAvailable());
    }

    public boolean isOfAnyType(EnumSet<ConnectionBlockType> types) {
        for (ConnectionBlockType type : types) {
            if (isOfType(this.types, type)) {
                return true;
            }
        }

        return false;
    }

    public TileEntity getTileEntity() {
        return tileEntity;
    }

    /**
     * Whether the world currently has this tile entity at its position.
     */
    public boolean isAvailable() {
        return isLoaded() && isCurrent();
    }

    /**
     * Whether the world has something else at the position of this tile entity.
     */
    public boolean isOutdated() {
        return isLoaded() && !isCurrent();
    }

    private boolean isLoaded() {
        return tileEntity.getWorldObj().blockExists(tileEntity.xCoord, tileEntity.yCoord, tileEntity.zCoord);
    }

    private boolean isCurrent() {
        TileEntity current = tileEntity.getWorldObj()
                .getTileEntity(tileEntity.xCoord, tileEntity.yCoord, tileEntity.zCoord);
        return current == tileEntity || current instanceof TileEntityCluster
                && ((TileEntityCluster) current).getElements().contains(tileEntity);
    }

    /** Keep a listener at the same inventory id when its chunk is loaded again. */
    void refreshListener(TileEntityManager manager) {
        if (!(tileEntity instanceof ISystemListener) || !isLoaded()) {
            return;
        }
        refreshConnection(manager);
    }

    void refreshConnection(TileEntityManager manager) {
        if (types.isEmpty()) {
            return;
        }
        TileEntity current = currentTile();
        if (current != null && current != tileEntity) {
            if (tileEntity instanceof ISystemListener) {
                ((ISystemListener) tileEntity).removed(manager);
                ((ISystemListener) current).added(manager);
            }
            tileEntity = current;
        }
    }

    /** Keep the slot when a block beyond an unloaded cable is recreated at the same position. */
    ConnectionBlock currentCopy() {
        TileEntity current = currentTile();
        if (current == null) {
            return null;
        }
        ConnectionBlock copy = new ConnectionBlock(this);
        copy.tileEntity = current;
        return copy;
    }

    private TileEntity currentTile() {
        TileEntity current = tileEntity.getWorldObj()
                .getTileEntity(tileEntity.xCoord, tileEntity.yCoord, tileEntity.zCoord);
        if (current instanceof TileEntityCluster) {
            for (TileEntityClusterElement element : ((TileEntityCluster) current).getElements()) {
                if (element.getClass() == tileEntity.getClass()) {
                    ((TileEntityCluster) current).setWorldObject(element);
                    current = element;
                    break;
                }
            }
        }
        return current != null && current.getClass() == tileEntity.getClass() ? current : null;
    }

    public void setId(int id) {
        this.id = id;
    }

    @Override
    public int getId() {
        return id;
    }

    @Override
    public void draw(GuiManager gui, int x, int y) {
        gui.drawBlock(tileEntity, x, y);
    }

    @Override
    public String getDescription(GuiManager gui) {
        String str = gui.getBlockName(tileEntity);

        if (HAS_ADDONS) str = ADDONS_HOOKS.fixToolTip(str, this.tileEntity);

        str += getVariableTag(gui);

        str += "\n" + Localization.X
                + ": "
                + tileEntity.xCoord
                + " "
                + Localization.Y
                + ": "
                + tileEntity.yCoord
                + " "
                + Localization.Z
                + ": "
                + tileEntity.zCoord;
        int distance = getDistance(gui.getManager());
        str += "\n" + distance + " " + (distance > 1 ? Localization.BLOCKS_AWAY : Localization.BLOCK_AWAY);
        str += "\n" + cableDistance + " " + (cableDistance > 1 ? Localization.CABLES_AWAY : Localization.CABLE_AWAY);

        return str;
    }

    public int getDistance(TileEntityManager manager) {
        return (int) Math.round(
                Math.sqrt(
                        manager.getDistanceFrom(
                                tileEntity.xCoord + 0.5,
                                tileEntity.yCoord + 0.5,
                                tileEntity.zCoord + 0.5)));
    }

    public int getCableDistance() {
        return cableDistance;
    }

    @Override
    public String getName(GuiManager gui) {
        return gui.getBlockName(tileEntity);
    }

    @Override
    public boolean isVariable() {
        return false;
    }

    @SideOnly(Side.CLIENT)
    private String getVariableTag(GuiManager gui) {
        int count = 0;
        String result = "";

        if (GuiScreen.isShiftKeyDown()) {
            for (Variable variable : gui.getManager().getVariables()) {
                if (isPartOfVariable(variable)) {
                    result += "\n" + variable.getDescription(gui);
                    count++;
                }
            }
        }

        return count == 0 ? "" : result;
    }

    @SideOnly(Side.CLIENT)
    public boolean isPartOfVariable(Variable variable) {
        return variable.isValid() && ((ComponentMenuContainer) variable.getDeclaration().getMenus().get(2))
                .getSelectedInventories().contains(id);
    }
}
