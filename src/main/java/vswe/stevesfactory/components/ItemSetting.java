package vswe.stevesfactory.components;

import static vswe.stevesfactory.compat.Compat.ADDONS_HOOKS;
import static vswe.stevesfactory.compat.Compat.HAS_ADDONS;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.OreDictionary;

import vswe.stevesfactory.Localization;
import vswe.stevesfactory.network.DataBitHelper;
import vswe.stevesfactory.network.DataReader;
import vswe.stevesfactory.network.DataWriter;

public class ItemSetting extends Setting {

    private FuzzyMode fuzzyMode;
    private ItemStack item;

    public boolean dmgHigherSet = false;
    private int dmgHigherThan = 0;
    public boolean dmgLowerSet = false;
    private int dmgLowerThan = 0;

    public ItemSetting(int id) {
        super(id);
    }

    @Override
    public List<String> getMouseOver() {
        if (item != null && GuiScreen.isShiftKeyDown()) {
            return ComponentMenuItem.getToolTip(item);
        }

        List<String> ret = new ArrayList<String>();

        if (item == null) {
            ret.add(Localization.NO_ITEM_SELECTED.toString());
        } else {
            ret.add(ComponentMenuItem.getDisplayName(item));
        }

        ret.add("");
        ret.add(Localization.CHANGE_ITEM.toString());
        if (item != null) {
            ret.add(Localization.EDIT_SETTING.toString());
            ret.add(Localization.FULL_DESCRIPTION.toString());
        }

        return ret;
    }

    @Override
    public void clear() {
        super.clear();

        fuzzyMode = FuzzyMode.PRECISE;
        item = null;
    }

    @Override
    public int getAmount() {
        return item == null ? 0 : item.stackSize;
    }

    @Override
    public void setAmount(int val) {
        if (item != null) {
            item.stackSize = val;
        }
    }

    @Override
    public boolean isValid() {
        return item != null;
    }

    public FuzzyMode getFuzzyMode() {
        return fuzzyMode;
    }

    public void setFuzzyMode(FuzzyMode fuzzy) {
        this.fuzzyMode = fuzzy;
    }

    public ItemStack getItem() {
        return item;
    }

    public void setItem(ItemStack item) {
        this.item = item;
    }

    public boolean getDmgHigherSet() {
        return dmgHigherSet;
    }

    public void setDmgHigherSet(boolean dmgHigherSet) {
        this.dmgHigherSet = dmgHigherSet;
    }

    public boolean getDmgLowerSet() {
        return dmgLowerSet;
    }

    public void setDmgLowerSet(boolean dmgLowerSet) {
        this.dmgLowerSet = dmgLowerSet;
    }

    public int getDmgHigherThan() {
        return dmgHigherThan;
    }

    public void setDmgHigherThan(int dmgHigherThan) {

        this.dmgHigherThan= Math.min(item.getMaxDamage(), dmgHigherThan);
    }

    public int getDmgLowerThan() {
        return dmgLowerThan;
    }

    public void setDmgLowerThan(int dmgLowerThan) {

        this.dmgLowerThan= Math.max(0, dmgLowerThan);
    }

    @Override
    public void writeData(DataWriter dw) {
        dw.writeData(Item.getIdFromItem(item.getItem()), DataBitHelper.MENU_ITEM_ID);
        dw.writeData(fuzzyMode.ordinal(), DataBitHelper.FUZZY_MODE);
        dw.writeData(item.getItemDamage(), DataBitHelper.MENU_ITEM_META);
        dw.writeNBT(item.getTagCompound());

        dw.writeBoolean(dmgHigherSet);
        dw.writeData(dmgHigherThan, DataBitHelper.MENU_ITEM_META);
        dw.writeBoolean(dmgLowerSet);
        dw.writeData(dmgLowerThan, DataBitHelper.MENU_ITEM_META);
    }

    @Override
    public void readData(DataReader dr) {
        int id = dr.readData(DataBitHelper.MENU_ITEM_ID);
        fuzzyMode = FuzzyMode.values()[dr.readData(DataBitHelper.FUZZY_MODE)];
        int meta = dr.readData(DataBitHelper.MENU_ITEM_META);
        item = new ItemStack(Item.getItemById(id), 1, meta);
        item.setTagCompound(dr.readNBT());

        dmgHigherSet = dr.readBoolean();
        dmgHigherThan = dr.readData(DataBitHelper.MENU_ITEM_META);
        dmgLowerSet = dr.readBoolean();
        dmgLowerThan = dr.readData(DataBitHelper.MENU_ITEM_META);
    }

    @Override
    public void copyFrom(Setting setting) {
        item = ((ItemSetting) setting).getItem().copy();
        fuzzyMode = ((ItemSetting) setting).fuzzyMode;

        dmgHigherSet = ((ItemSetting) setting).getDmgHigherSet();
        dmgHigherThan = ((ItemSetting) setting).getDmgHigherThan();
        dmgLowerSet = ((ItemSetting) setting).getDmgLowerSet();
        dmgLowerThan = ((ItemSetting) setting).getDmgLowerThan();
    }

    @Override
    public int getDefaultAmount() {
        return 1;
    }

    private static final String NBT_SETTING_ITEM_ID = "ItemId";
    private static final String NBT_SETTING_ITEM_DMG = "ItemDamage";
    private static final String NBT_SETTING_FUZZY_OLD = "Fuzzy";
    private static final String NBT_SETTING_FUZZY = "FuzzyMode";
    private static final String NBT_SETTING_ITEM_COUNT = "ItemCount";
    private static final String NBT_TAG = "tag"; // must be "tag" to match the vanilla value, see ItemStack.readFromNBT
    private static final String NBT_SETTING_DAMAGE_HIGHER_SET = "DmgHigherSet";
    private static final String NBT_SETTING_DAMAGE_HIGHER_THAN = "DmgHigherThan";
    private static final String NBT_SETTING_DAMAGE_LOWER_SET = "DmgLowerSet";
    private static final String NBT_SETTING_DAMAGE_LOWER_THAN = "DmgLowerThan";

    @Override
    public void load(NBTTagCompound settingTag) {
        item = new ItemStack(
                Item.getItemById(settingTag.getShort(NBT_SETTING_ITEM_ID)),
                settingTag.getShort(NBT_SETTING_ITEM_COUNT),
                settingTag.getShort(NBT_SETTING_ITEM_DMG));

        // used to be a boolean
        if (settingTag.hasKey(NBT_SETTING_FUZZY_OLD)) {
            fuzzyMode = settingTag.getBoolean(NBT_SETTING_FUZZY_OLD) ? FuzzyMode.FUZZY : FuzzyMode.PRECISE;
        } else {
            fuzzyMode = FuzzyMode.values()[settingTag.getByte(NBT_SETTING_FUZZY)];
        }

        if (settingTag.hasKey(NBT_TAG)) {
            item.setTagCompound(settingTag.getCompoundTag(NBT_TAG));
        } else {
            item.setTagCompound(null);
        }

        dmgHigherSet = settingTag.getBoolean(NBT_SETTING_DAMAGE_HIGHER_SET);
        dmgHigherThan = settingTag.getShort(NBT_SETTING_DAMAGE_HIGHER_THAN);
        dmgLowerSet = settingTag.getBoolean(NBT_SETTING_DAMAGE_LOWER_SET);
        dmgLowerThan = settingTag.getShort(NBT_SETTING_DAMAGE_LOWER_THAN);

        if (HAS_ADDONS) this.item = ADDONS_HOOKS.fixLoadingStack(this.item);
    }

    @Override
    public void save(NBTTagCompound settingTag) {
        settingTag.setShort(NBT_SETTING_ITEM_ID, (short) Item.getIdFromItem(item.getItem()));
        settingTag.setShort(NBT_SETTING_ITEM_COUNT, (short) item.stackSize);
        settingTag.setShort(NBT_SETTING_ITEM_DMG, (short) item.getItemDamage());
        settingTag.setByte(NBT_SETTING_FUZZY, (byte) fuzzyMode.ordinal());
        settingTag.setBoolean(NBT_SETTING_DAMAGE_HIGHER_SET, dmgHigherSet);
        settingTag.setShort(NBT_SETTING_DAMAGE_HIGHER_THAN, (short)dmgHigherThan);
        settingTag.setBoolean(NBT_SETTING_DAMAGE_LOWER_SET, dmgLowerSet);
        settingTag.setShort(NBT_SETTING_DAMAGE_LOWER_THAN, (short)dmgLowerThan);
        if (item.getTagCompound() != null) {
            settingTag.setTag(NBT_TAG, item.getTagCompound());
        }
    }

    @Override
    public boolean isContentEqual(Setting otherSetting) {
        return Item.getIdFromItem(item.getItem()) == Item.getIdFromItem(((ItemSetting) otherSetting).item.getItem())
                && ItemStack.areItemStackTagsEqual(item, ((ItemSetting) otherSetting).item);
    }

    @Override
    public void setContent(Object obj) {
        item = ((ItemStack) obj).copy();
    }

    public boolean isEqualForCommandExecutor(ItemStack other) {
        if (!isValid() || other == null) {
            return false;
        } else {
            switch (fuzzyMode) {
                case ORE_DICTIONARY:
                    int id = OreDictionary.getOreID(this.getItem());
                    if (id != -1) {
                        return id == OreDictionary.getOreID(other);
                    }
                    // note that this falls through into the precise one, this is on purpose
                case PRECISE:
                    return Item.getIdFromItem(this.getItem().getItem()) == Item.getIdFromItem(other.getItem())
                            && (this.getDmgHigherSet() || this.getDmgLowerSet() || this.getItem().getItemDamage() == other.getItemDamage())
                            && checkHigherThanDamage(other)
                            && checkLowerThanDamage(other)
                            && ItemStack.areItemStackTagsEqual(getItem(), other);
                case NBT_FUZZY:
                    return Item.getIdFromItem(this.getItem().getItem()) == Item.getIdFromItem(other.getItem())
                            && (this.getDmgHigherSet() || this.getDmgLowerSet() || this.getItem().getItemDamage() == other.getItemDamage())
                            && checkHigherThanDamage(other)
                            && checkLowerThanDamage(other);
                case FUZZY:
                    return Item.getIdFromItem(this.getItem().getItem()) == Item.getIdFromItem(other.getItem());
                case MOD_GROUPING:
                    return ModItemHelper.areItemsFromSameMod(this.getItem().getItem(), other.getItem());
                case ALL:
                    return true;
                default:
                    return false;
            }
        }
    }

    //Would it make more sense for it to check by this.getHigherThan() < other.getItemDamage()?
    //This way feels easier to read by players
    private boolean checkHigherThanDamage(ItemStack other) {
        if (!this.getDmgHigherSet()) return true;
        int damageDiff = (other.getMaxDamage() - other.getItemDamage());

        return this.getDmgHigherThan() < damageDiff;
    }

    private boolean checkLowerThanDamage(ItemStack other) {
        if (!this.getDmgLowerSet()) return true;
        int damageDiff = (other.getMaxDamage() - other.getItemDamage());

        return this.getDmgLowerThan() > damageDiff;
    }

    public boolean canChangeMetaData() {
        return true;
    }
}
