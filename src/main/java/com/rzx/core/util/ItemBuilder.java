package com.rzx.core.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Fluent builder for {@link ItemStack} with Adventure/MiniMessage, Skull, Leather dye, and Flag utilities.
 */
public class ItemBuilder {

    private final ItemStack itemStack;

    public ItemBuilder(Material material) {
        this.itemStack = new ItemStack(material);
    }

    public ItemBuilder(Material material, int amount) {
        this.itemStack = new ItemStack(material, amount);
    }

    public ItemBuilder(ItemStack itemStack) {
        this.itemStack = itemStack != null ? itemStack.clone() : new ItemStack(Material.AIR);
    }

    public ItemBuilder name(Component displayName) {
        itemStack.editMeta(meta -> meta.displayName(displayName));
        return this;
    }

    public ItemBuilder name(String miniMessageText) {
        return name(MiniMessage.miniMessage().deserialize(miniMessageText));
    }

    public ItemBuilder lore(Component... lines) {
        itemStack.editMeta(meta -> meta.lore(Arrays.asList(lines)));
        return this;
    }

    public ItemBuilder lore(List<Component> lines) {
        itemStack.editMeta(meta -> meta.lore(lines));
        return this;
    }

    public ItemBuilder lore(String... miniMessageLines) {
        List<Component> list = new ArrayList<>(miniMessageLines.length);
        for (String line : miniMessageLines) {
            list.add(MiniMessage.miniMessage().deserialize(line));
        }
        return lore(list);
    }

    public ItemBuilder addLore(Component line) {
        itemStack.editMeta(meta -> {
            List<Component> currentLore = meta.hasLore() && meta.lore() != null
                    ? new ArrayList<>(meta.lore())
                    : new ArrayList<>();
            currentLore.add(line);
            meta.lore(currentLore);
        });
        return this;
    }

    public ItemBuilder addLore(String miniMessageLine) {
        return addLore(MiniMessage.miniMessage().deserialize(miniMessageLine));
    }

    public ItemBuilder clearLore() {
        itemStack.editMeta(meta -> meta.lore(Collections.emptyList()));
        return this;
    }

    public ItemBuilder enchant(Enchantment enchantment, int level) {
        itemStack.editMeta(meta -> meta.addEnchant(enchantment, level, true));
        return this;
    }

    public ItemBuilder glow(boolean glow) {
        itemStack.editMeta(meta -> {
            if (glow) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            } else {
                meta.removeEnchant(Enchantment.UNBREAKING);
                meta.removeItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
        });
        return this;
    }

    public ItemBuilder flags(ItemFlag... flags) {
        itemStack.editMeta(meta -> meta.addItemFlags(flags));
        return this;
    }

    public ItemBuilder unbreakable(boolean unbreakable) {
        itemStack.editMeta(meta -> meta.setUnbreakable(unbreakable));
        return this;
    }

    public ItemBuilder amount(int amount) {
        itemStack.setAmount(amount);
        return this;
    }

    public <Z> ItemBuilder persistentData(NamespacedKey key, PersistentDataType<?, Z> type, Z value) {
        itemStack.editMeta(meta -> meta.getPersistentDataContainer().set(key, type, value));
        return this;
    }

    public ItemBuilder customModelData(int data) {
        itemStack.editMeta(meta -> meta.setCustomModelData(data));
        return this;
    }

    public ItemBuilder color(Color color) {
        itemStack.editMeta(meta -> {
            if (meta instanceof LeatherArmorMeta leatherMeta) {
                leatherMeta.setColor(color);
            }
        });
        return this;
    }

    public ItemBuilder skullOwner(OfflinePlayer player) {
        itemStack.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setOwningPlayer(player);
            }
        });
        return this;
    }

    /** Builds and returns a clone of the constructed ItemStack. */
    public ItemStack build() {
        return itemStack.clone();
    }
}
