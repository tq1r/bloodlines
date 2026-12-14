package com.bloodlines.manager;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.util.ComponentUtil;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Builds custom items from items.yml using the Paper Item Data Component API:
 * {@code custom-model-data}, {@code item-model}, {@code equippable}, and
 * {@code attribute-modifiers}. These hooks let admins attach Java resource
 * packs and Geyser custom-item mappings (see README).
 */
public class CustomItemManager {

    private final BloodlinesPlugin plugin;

    public CustomItemManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public ItemStack build(String itemId) {
        return build(itemId, 1);
    }

    public ItemStack build(String itemId, int amount) {
        var cfg = plugin.getConfigManager().getItem(itemId);
        if (cfg == null) {
            return null;
        }
        Material mat;
        try {
            mat = Material.valueOf(cfg.material().toUpperCase());
        } catch (IllegalArgumentException e) {
            mat = Material.NETHER_STAR;
        }
        ItemStack item = new ItemStack(mat, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(ComponentUtil.mm(cfg.name()));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            for (String line : cfg.lore()) {
                lore.add(ComponentUtil.mm(line));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
        }

        // Enchantments (visual + functional).
        for (var e : cfg.enchantments().entrySet()) {
            try {
                Enchantment ench = Enchantment.getByKey(NamespacedKey.minecraft(e.getKey().toLowerCase()));
                if (ench != null) {
                    item.addUnsafeEnchantment(ench, e.getValue());
                }
            } catch (Exception ignored) {
            }
        }

        // --- Data Components (Paper 26.3) ---
        if (cfg.customModelData() > 0) {
            item.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                    io.papermc.paper.datacomponent.item.CustomModelData.customModelData()
                            .addFloat((float) cfg.customModelData())
                            .build());
        }
        if (cfg.itemModel() != null && !cfg.itemModel().isBlank()) {
            String[] parts = cfg.itemModel().split(":", 2);
            String ns = parts.length == 2 ? parts[0] : "bloodlines";
            String key = parts.length == 2 ? parts[1] : parts[0];
            item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey(ns, key));
        }
        if (cfg.equippable() != null && !cfg.equippable().isBlank()) {
            try {
                EquipmentSlot slot = EquipmentSlot.valueOf(cfg.equippable().toUpperCase());
                item.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(slot));
            } catch (IllegalArgumentException ignored) {
            }
        }

        // Attribute modifiers via component API (attack damage / armor flavor).
        // Kept minimal so vanilla balance stays sane; lore explains the rest.
        if (isWeapon(mat)) {
            AttributeModifier mod = new AttributeModifier(
                    new NamespacedKey(plugin, itemId.toLowerCase() + "_dmg"),
                    3.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND);
            ItemAttributeModifiers mods = ItemAttributeModifiers.itemAttributes()
                    .addModifier(Attribute.ATTACK_DAMAGE, mod, EquipmentSlotGroup.MAINHAND,
                            io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay.hidden())
                    .build();
            item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, mods);
        }
        return item;
    }

    private boolean isWeapon(Material mat) {
        return mat.name().contains("SWORD") || mat.name().contains("AXE") || mat.name().contains("HOE");
    }

    /** True if the stack is one of our custom items (by item-model key). */
    public String identify(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        net.kyori.adventure.key.Key model = item.getData(DataComponentTypes.ITEM_MODEL);
        if (model == null) {
            return null;
        }
        String key = model.namespace() + ":" + model.value();
        for (var cfg : plugin.getConfigManager().getItems().values()) {
            if (key.equalsIgnoreCase(cfg.itemModel())) {
                return cfg.id();
            }
        }
        return null;
    }

    public boolean isRaceExclusive(ItemStack item, com.bloodlines.model.RaceType race) {
        String id = identify(item);
        if (id == null) {
            return false;
        }
        var cfg = plugin.getConfigManager().getItem(id);
        if (cfg == null || cfg.race() == null || cfg.race().isBlank() || cfg.race().equalsIgnoreCase("ANY")) {
            return true; // universal items usable by all
        }
        return cfg.race().equalsIgnoreCase(race.name());
    }
}
