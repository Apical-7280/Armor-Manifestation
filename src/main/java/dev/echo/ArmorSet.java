package dev.echo;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import static net.minecraft.entity.attribute.EntityAttributes.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/** The mask is the single source of truth for skill gates, enchantments and trims. */
record ArmorSet(Aspect aspect,int mask,int variant) {
    ArmorSet(Aspect aspect,int mask) {this(aspect,mask,0);}
    static final ArmorSet EMPTY=new ArmorSet(null,0);
    static final String[] SLOT_NAMES={"头","胸","腿","足"};
    static final int[] PRIORITY={1,2,0,3};
    private static final int[] REQUIRED={2,3,3,4};
    private static final UUID PASSIVE_ID=UUID.fromString("155c052d-7f7d-4c72-8ad5-dcc1075d7e52");

    static ArmorSet worn(PlayerEntity player) {
        if(!player.isAlive() || player.isSpectator()) return EMPTY;
        Aspect[] pieces=new Aspect[4];
        for(int i=0;i<4;i++) {
            var slot=Aspect.SLOTS[i];
            pieces[i]=Aspect.piece(player.getEquippedStack(slot),slot);
        }
        Aspect best=null;
        int bestMask=0,seen=0;
        // A tie resolves to one material. Nothing from the other slots is inherited.
        for(int index:PRIORITY) {
            if(pieces[index]==null || (seen & 1<<index)!=0) continue;
            int slots=0;
            for(int j=0;j<4;j++) if(pieces[j]==pieces[index]) slots|=1<<j;
            seen|=slots;
            if(Integer.bitCount(slots)>Integer.bitCount(bestMask)) {
                best=pieces[index];
                bestMask=slots;
            }
        }
        return best==null?EMPTY:new ArmorSet(best,bestMask);
    }

    // A special item is its own loadout. Mask zero deliberately excludes all
    // armor enchantments, trims and passives, including those on a turtle shell.
    static ArmorSet resolve(PlayerEntity p,Aspect preference) {
        if(!p.isAlive() || p.isSpectator()) return EMPTY;
        if(preference!=null) {
            if(preference.linked()) {
                var chosen=LinkedEquipment.find(p,preference);
                if(chosen.allows(0)) return chosen;
            } else if(preference.equipped(p)) return new ArmorSet(preference,0);
        }
        ArmorSet armor=worn(p);
        if(armor.allows(0)) return armor;
        for(Aspect a:Aspect.ALL) if(a.special() && a.equipped(p)) return new ArmorSet(a,0);
        for(Aspect a:LinkedEquipment.ENABLED) {
            ArmorSet found=LinkedEquipment.find(p,a);
            if(found.allows(0)) return found;
            if(armor.aspect()==null && found.aspect()!=null) armor=found;
        }
        return armor;
    }
    static List<Aspect> candidates(PlayerEntity p) {
        List<Aspect> options=new ArrayList<>();
        ArmorSet armor=worn(p);
        if(armor.allows(0)) options.add(armor.aspect());
        for(Aspect a:Aspect.ALL) if(a.equipped(p)) options.add(a);
        return options;
    }
    boolean special() {return aspect!=null && aspect.special();}
    boolean linked() {return aspect!=null && aspect.linked();}
    boolean vanillaArmor() {return aspect!=null && aspect.material!=null;}
    boolean single() {return special() || aspect==Aspect.MACHINE;}
    int pieces() {return special()?1:Integer.bitCount(mask);}
    boolean includes(int slot) {return (mask & 1<<slot)!=0;}
    static int required(int skill) {return REQUIRED[skill];}
    boolean allows(int skill) {return single() || pieces()>=required(skill);}
    String stage() {
        if(single()) return "单件显现";
        if(linked() && pieces()==1) return "尚未共鸣";
        return switch(pieces()) {
            case 1 -> "被动";
            case 2 -> "局部显现";
            case 3 -> "完整显现";
            case 4 -> "完整共鸣";
            default -> "未装备";
        };
    }

    enum Passive {
        LIGHT(GENERIC_MOVEMENT_SPEED,.03,Operation.MULTIPLY_BASE,"移速 +3%"),
        QUICK(GENERIC_ATTACK_SPEED,.04,Operation.MULTIPLY_BASE,"攻击速度 +4%"),
        PLATE(GENERIC_ARMOR,1,Operation.ADDITION,"护甲 +1"),
        LUCK(GENERIC_LUCK,1,Operation.ADDITION,"幸运 +1"),
        HARD(GENERIC_ARMOR_TOUGHNESS,1,Operation.ADDITION,"盔甲韧性 +1"),
        HEAVY(GENERIC_KNOCKBACK_RESISTANCE,.05,Operation.ADDITION,"抗击退 +5%");

        final EntityAttribute attribute;
        final EntityAttributeModifier modifier;
        final String label;
        Passive(EntityAttribute attribute,double amount,Operation op,String label) {
            this.attribute=attribute;
            this.modifier=new EntityAttributeModifier(PASSIVE_ID,"Armor Echo passive",amount,op);
            this.label=label;
        }
        void apply(ServerPlayerEntity player,boolean enabled) {
            var instance=player.getAttributeInstance(attribute);
            if(instance==null) return;
            if(enabled && instance.getModifier(PASSIVE_ID)==null) instance.addTemporaryModifier(modifier);
            if(!enabled) instance.removeModifier(PASSIVE_ID);
        }
    }
    Passive passive() {
        return switch(aspect) {
            case LEAF -> Passive.LIGHT;
            case CHAIN -> Passive.QUICK;
            case IRON -> Passive.PLATE;
            case GOLD -> Passive.LUCK;
            case GEM -> Passive.HARD;
            case ASH -> Passive.HEAVY;
            default -> throw new IllegalStateException("Only armor sets have passive attributes");
        };
    }
}
