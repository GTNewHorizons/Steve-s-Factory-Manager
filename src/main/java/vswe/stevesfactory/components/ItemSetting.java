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

    // largest value that fits in DataBitHelper.MENU_ITEM_META and the NBT short
    private static final int MAX_FILTER_VALUE = Short.MAX_VALUE;

    private FuzzyMode fuzzyMode;
    private ItemStack item;

    public boolean durabilityAboveEnabled = false;
    private int durabilityAbove = 0;
    public boolean durabilityBelowEnabled = false;
    private int durabilityBelow = 0;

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
        resetDurabilityFilter();
    }

    private void resetDurabilityFilter() {
        durabilityAboveEnabled = false;
        durabilityAbove = 0;
        durabilityBelowEnabled = false;
        durabilityBelow = 0;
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
        resetDurabilityFilter();
    }

    public boolean getDurabilityAboveEnabled() {
        return durabilityAboveEnabled;
    }

    public void setDurabilityAboveEnabled(boolean durabilityAboveEnabled) {
        this.durabilityAboveEnabled = durabilityAboveEnabled;
    }

    public boolean getDurabilityBelowSet() {
        return durabilityBelowEnabled;
    }

    public void setDurabilityBelow(boolean durabilityBelow) {
        this.durabilityBelowEnabled = durabilityBelow;
    }

    public int getDurabilityAbove() {
        return durabilityAbove;
    }

    public void setDurabilityAbove(int durabilityAbove) {
        int max = item != null && item.getMaxDamage() > 0 ? item.getMaxDamage() : MAX_FILTER_VALUE;
        this.durabilityAbove = Math.min(max, durabilityAbove);
    }

    public int getDurabilityBelow() {
        return durabilityBelow;
    }

    public void setDurabilityBelow(int durabilityBelow) {
        this.durabilityBelow = Math.max(0, Math.min(MAX_FILTER_VALUE, durabilityBelow));
    }

    @Override
    public void writeData(DataWriter dw) {
        dw.writeData(Item.getIdFromItem(item.getItem()), DataBitHelper.MENU_ITEM_ID);
        dw.writeData(fuzzyMode.ordinal(), DataBitHelper.FUZZY_MODE);
        dw.writeData(item.getItemDamage(), DataBitHelper.MENU_ITEM_META);
        dw.writeNBT(item.getTagCompound());

        dw.writeBoolean(durabilityAboveEnabled);
        dw.writeData(durabilityAbove, DataBitHelper.MENU_ITEM_META);
        dw.writeBoolean(durabilityBelowEnabled);
        dw.writeData(durabilityBelow, DataBitHelper.MENU_ITEM_META);
    }

    @Override
    public void readData(DataReader dr) {
        int id = dr.readData(DataBitHelper.MENU_ITEM_ID);
        fuzzyMode = FuzzyMode.values()[dr.readData(DataBitHelper.FUZZY_MODE)];
        int meta = dr.readData(DataBitHelper.MENU_ITEM_META);
        item = new ItemStack(Item.getItemById(id), 1, meta);
        item.setTagCompound(dr.readNBT());

        durabilityAboveEnabled = dr.readBoolean();
        durabilityAbove = dr.readData(DataBitHelper.MENU_ITEM_META);
        durabilityBelowEnabled = dr.readBoolean();
        durabilityBelow = dr.readData(DataBitHelper.MENU_ITEM_META);
    }

    @Override
    public void copyFrom(Setting setting) {
        item = ((ItemSetting) setting).getItem().copy();
        fuzzyMode = ((ItemSetting) setting).fuzzyMode;

        durabilityAboveEnabled = ((ItemSetting) setting).getDurabilityAboveEnabled();
        durabilityAbove = ((ItemSetting) setting).getDurabilityAbove();
        durabilityBelowEnabled = ((ItemSetting) setting).getDurabilityBelowSet();
        durabilityBelow = ((ItemSetting) setting).getDurabilityBelow();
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
    private static final String NBT_SETTING_DURABILITY_ABOVE_ENABLED = "DurabilityAboveEnabled";
    private static final String NBT_SETTING_DURABILITY_ABOVE = "DurabilityAbove";
    private static final String NBT_SETTING_DURABILITY_BELOW_ENABLED = "DurabilityBelowEnabled";
    private static final String NBT_SETTING_DURABILITY_BELOW = "DurabilityBelow";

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

        durabilityAboveEnabled = settingTag.getBoolean(NBT_SETTING_DURABILITY_ABOVE_ENABLED);
        durabilityAbove = settingTag.getShort(NBT_SETTING_DURABILITY_ABOVE);
        durabilityBelowEnabled = settingTag.getBoolean(NBT_SETTING_DURABILITY_BELOW_ENABLED);
        durabilityBelow = settingTag.getShort(NBT_SETTING_DURABILITY_BELOW);

        if (HAS_ADDONS) this.item = ADDONS_HOOKS.fixLoadingStack(this.item);
    }

    @Override
    public void save(NBTTagCompound settingTag) {
        settingTag.setShort(NBT_SETTING_ITEM_ID, (short) Item.getIdFromItem(item.getItem()));
        settingTag.setShort(NBT_SETTING_ITEM_COUNT, (short) item.stackSize);
        settingTag.setShort(NBT_SETTING_ITEM_DMG, (short) item.getItemDamage());
        settingTag.setByte(NBT_SETTING_FUZZY, (byte) fuzzyMode.ordinal());
        settingTag.setBoolean(NBT_SETTING_DURABILITY_ABOVE_ENABLED, durabilityAboveEnabled);
        settingTag.setShort(NBT_SETTING_DURABILITY_ABOVE, (short) durabilityAbove);
        settingTag.setBoolean(NBT_SETTING_DURABILITY_BELOW_ENABLED, durabilityBelowEnabled);
        settingTag.setShort(NBT_SETTING_DURABILITY_BELOW, (short) durabilityBelow);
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
        resetDurabilityFilter();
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
                            && (this.usesDurabilityFilter()
                                    ? this.isDurabilityAbove(other) && this.isDurabilityBelow(other)
                                    : this.getItem().getItemDamage() == other.getItemDamage())
                            && ItemStack.areItemStackTagsEqual(getItem(), other);
                case NBT_FUZZY:
                    return Item.getIdFromItem(this.getItem().getItem()) == Item.getIdFromItem(other.getItem())
                            && (this.usesDurabilityFilter()
                                    ? this.isDurabilityAbove(other) && this.isDurabilityBelow(other)
                                    : this.getItem().getItemDamage() == other.getItemDamage());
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

    private boolean isDurabilityAbove(ItemStack other) {
        if (!this.getDurabilityAboveEnabled()) return true;
        return this.getDurabilityAbove() < getFilterValue(other);
    }

    private boolean isDurabilityBelow(ItemStack other) {
        if (!this.getDurabilityBelowSet()) return true;
        return this.getDurabilityBelow() > getFilterValue(other);
    }

    public boolean canChangeMetaData() {
        return true;
    }

    private boolean usesDurabilityFilter() {
        return getDurabilityAboveEnabled() || getDurabilityBelowSet();
    }

    private int getFilterValue(ItemStack stack) {
        return stack.getMaxDamage() > 0 ? stack.getMaxDamage() - stack.getItemDamage() : stack.getItemDamage();
    }
}
