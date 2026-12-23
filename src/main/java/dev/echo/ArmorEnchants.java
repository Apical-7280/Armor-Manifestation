package dev.echo;

import java.util.Map;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import static net.minecraft.enchantment.Enchantments.*;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;

// Only the four armor slots contribute. In particular, a held Mending tool does
// not grant SP. Clamp each piece independently before adding the levels.
record ArmorEnchants(int protection, int fire, int blast, int projectile, int thorns,
                     int unbreaking, int mending, int feather, int depth, int soul, int frost) {
    static final ArmorEnchants NONE=new ArmorEnchants(0,0,0,0,0,0,0,0,0,0,0);

    private static int level(Map<Enchantment,Integer> map,Enchantment enchantment) {
        return Math.max(0,Math.min(enchantment.getMaxLevel(),map.getOrDefault(enchantment,0)));
    }

    static ArmorEnchants read(PlayerEntity p,ArmorSet set) {
        int protection=0,fire=0,blast=0,projectile=0,thorns=0,unbreaking=0,mending=0;
        int feather=0,depth=0,soul=0,frost=0;
        for(int i=0;i<Aspect.SLOTS.length;i++) {
            if(!set.includes(i)) continue;
            EquipmentSlot slot=Aspect.SLOTS[i];
            var stack=p.getEquippedStack(slot);
            if(!stack.hasEnchantments()) continue;
            var enchantments=EnchantmentHelper.get(stack);
            protection+=level(enchantments,PROTECTION);
            fire+=level(enchantments,FIRE_PROTECTION);
            blast+=level(enchantments,BLAST_PROTECTION);
            projectile+=level(enchantments,PROJECTILE_PROTECTION);
            thorns+=level(enchantments,THORNS);
            unbreaking+=level(enchantments,UNBREAKING);
            mending+=level(enchantments,MENDING);
            if(slot==EquipmentSlot.FEET) {
                feather=level(enchantments,FEATHER_FALLING);
                depth=level(enchantments,DEPTH_STRIDER);
                soul=level(enchantments,SOUL_SPEED);
                frost=level(enchantments,FROST_WALKER);
            }
        }
        return new ArmorEnchants(protection,fire,blast,projectile,thorns,unbreaking,mending,
                                 feather,depth,soul,frost);
    }

    int blockPercent() {return 2*protection;}
    int interceptPercent() {return 4*projectile;}
    int shockPercent() {return 2*blast;}
    int airPercent() {return 5*feather;}
    int speedPercent() {return 4*soul;}
    int discountPercent() {return 2*unbreaking;}
    int quenchTicks() {return 100-5*fire;}
    float counterDamage() {return 2+.5f*thorns;}
    float shockMultiplier() {return 1+shockPercent()/100f;}
    int cost(int slot) {
        return Math.max(1,Aspect.COST[slot]*(100-discountPercent())/100);
    }

    void write(PacketByteBuf b) {
        b.writeByte(protection).writeByte(fire).writeByte(blast).writeByte(projectile)
            .writeByte(thorns).writeByte(unbreaking).writeByte(mending).writeByte(feather)
            .writeByte(depth).writeByte(soul).writeByte(frost);
    }
    static ArmorEnchants read(PacketByteBuf b) {
        return new ArmorEnchants(b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
            b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
            b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte());
    }
}
