package com.voltworks.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;


/** Carbon-fiber Nano Suit: tougher than iron, repairs with carbon plates. */
public enum NanoArmorMaterial implements ArmorMaterial {
    NANO("nano", 33, new int[]{3, 8, 6, 3}, 12, SoundEvents.ARMOR_EQUIP_NETHERITE, 2.0F, 0.05F);

    private final String name;
    private final int durabilityMultiplier;
    private final int[] slotProtections;
    private final int enchantability;
    private final net.minecraft.sounds.SoundEvent sound;
    private final float toughness;
    private final float knockbackResistance;

    NanoArmorMaterial(String name, int durabilityMultiplier, int[] slotProtections, int enchantability,
                      net.minecraft.sounds.SoundEvent sound, float toughness, float knockbackResistance) {
        this.name = name;
        this.durabilityMultiplier = durabilityMultiplier;
        this.slotProtections = slotProtections;
        this.enchantability = enchantability;
        this.sound = sound;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    /** Base hit points per piece, same order as {@link #slotProtections}. */
    private static final int[] HEALTH = {11, 16, 15, 13};

    private static int indexOf(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 0;
            case CHESTPLATE -> 1;
            case LEGGINGS -> 2;
            case BOOTS -> 3;
        };
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return durabilityMultiplier * HEALTH[indexOf(type)];
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return slotProtections[indexOf(type)];
    }

    @Override
    public int getEnchantmentValue() {
        return enchantability;
    }

    @Override
    public net.minecraft.sounds.SoundEvent getEquipSound() {
        return sound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(com.voltworks.registration.Registration.CARBON_PLATE.get());
    }

    @Override
    public String getName() {
        return "voltworks:" + name;
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }
}
