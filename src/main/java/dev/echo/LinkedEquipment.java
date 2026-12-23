package dev.echo;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Keep optional items out of the vanilla registry bootstrap and class path. */
final class LinkedEquipment {
    private static final List<Aspect> LINKS=List.of(Aspect.MACHINE,Aspect.GARDEN,Aspect.ENGINE);
    static final List<Aspect> ENABLED=LINKS.stream().filter(a->FabricLoader.getInstance().isModLoaded(switch(a) {
        case MACHINE -> "create";
        case GARDEN -> "botania";
        case ENGINE -> "mekanism";
        default -> throw new IllegalArgumentException();
    })).toList();

    private static final String[] METALS={"manasteel","elementium","terrasteel"};
    private static final String[] METAL_NAMES={"魔钢","源质钢","泰拉钢"};
    private static final String[] PARTS={"helmet","chestplate","leggings","boots"};
    private static final String[] SUIT={"mekasuit_helmet","mekasuit_bodyarmor","mekasuit_pants","mekasuit_boots"};
    private static final Identifier[][] FLOWER=new Identifier[3][4];
    private static final Identifier[] MEKA=new Identifier[4];
    private static final Identifier GOGGLES=new Identifier("create","goggles");
    private static final Identifier TANK=new Identifier("create","copper_backtank");
    private static final Identifier NETHERITE_TANK=new Identifier("create","netherite_backtank");
    static {
        for(int i=0;i<4;i++) {
            MEKA[i]=new Identifier("mekanism",SUIT[i]);
            for(int j=0;j<3;j++) FLOWER[j][i]=new Identifier("botania",METALS[j]+"_"+PARTS[i]);
        }
    }
    static String label(ArmorSet set) {
        return switch(set.aspect()) {
            case MACHINE -> switch(set.variant()) {
                case 1 -> "铜背罐";
                case 2 -> "下界合金背罐";
                default -> "工程师护目镜";
            };
            case GARDEN -> METAL_NAMES[Math.min(2,set.variant())];
            case ENGINE -> "MekaSuit";
            default -> throw new IllegalArgumentException();
        };
    }
    private static Identifier id(PlayerEntity p,int slot) {
        return Registries.ITEM.getId(p.getEquippedStack(Aspect.SLOTS[slot]).getItem());
    }
    static ArmorSet find(PlayerEntity p,Aspect a) {
        if(!ENABLED.contains(a)) return ArmorSet.EMPTY;
        if(a==Aspect.MACHINE) {
            if(GOGGLES.equals(id(p,0))) return new ArmorSet(a,1,0);
            var chest=id(p,1);
            if(TANK.equals(chest)) return new ArmorSet(a,2,1);
            if(NETHERITE_TANK.equals(chest)) return new ArmorSet(a,2,2);
            return ArmorSet.EMPTY;
        }
        if(a==Aspect.ENGINE) {
            int mask=0;
            for(int i=0;i<4;i++) if(MEKA[i].equals(id(p,i))) mask|=1<<i;
            return mask==0?ArmorSet.EMPTY:new ArmorSet(a,mask);
        }
        // Keep each Botania metal in its own four bits. Break a 2+2 tie by
        // the same slot priority as vanilla armor, without inheriting bonuses.
        int masks=0;
        for(int i=0;i<4;i++) {
            var item=id(p,i);
            for(int j=0;j<3;j++) if(FLOWER[j][i].equals(item)) masks|=1<<(4*j+i);
        }
        int best=0,metal=0;
        for(int i:ArmorSet.PRIORITY) for(int j=0;j<3;j++) {
            int mask=(masks>>(j*4))&15;
            if((mask & 1<<i)!=0 && Integer.bitCount(mask)>Integer.bitCount(best)) {
                metal=j;
                best=mask;
            }
        }
        return best==0?ArmorSet.EMPTY:new ArmorSet(a,best,metal);
    }
}
