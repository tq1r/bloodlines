package com.bloodlines.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Shared holder for all Bloodlines chest GUIs. Bedrock-safe: standard
 * 27/54-slot inventories, no custom-font unicode hacks.
 */
public class GuiHolder implements InventoryHolder {

    public enum Type {
        HUB, SKILLS, QUESTS, FORGE, ASCEND
    }

    private final Type type;
    private final int page;

    public GuiHolder(Type type, int page) {
        this.type = type;
        this.page = page;
    }

    public Type getType() {
        return type;
    }

    public int getPage() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
