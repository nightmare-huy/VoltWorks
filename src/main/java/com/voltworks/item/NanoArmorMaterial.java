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

    @Override
    public int getDurabilityForSlot(ArmorItem.Type slot) {
        return durabilityMultiplier * slotProtections[slot.getIndex()];
    }

    @Override
    public int getDefenseForSlot(ArmorItem.Type slot) {
        return slotProtections[slot.getIndex()];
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
