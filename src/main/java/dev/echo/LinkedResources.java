package dev.echo;

import java.lang.reflect.Method;
import java.util.ServiceConfigurationError;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Optional APIs are resolved only when their own equipment is in use.
 * Minecraft parameter types are class literals so Loom remaps them normally. */
final class LinkedResources {
    static final int AUTO=4;
    static final int VISION=1,BOOST=2,DISSIPATION=4;
    private static final int[] MANA={70,180,260,720,15};
    private static final int[] FE={800,1600,3200,8000,160};
    private static final Logger LOG=LoggerFactory.getLogger("armor_echo");
    private static Mana mana;
    private static Energy energy;
    private static Modules modules;
    private static boolean manaError,energyError,moduleError;

    static String cost(Aspect a,int slot) {
        return switch(a) {
            case GARDEN -> MANA[slot]+" 魔力";
            case ENGINE -> FE[slot]+" FE";
            default -> "";
        };
    }
    /** An empty string indicates payment. Never allow a free cast on a missing API. */
    static String spend(ServerPlayerEntity p,ArmorSet set,int slot) {
        if(set.aspect()==Aspect.GARDEN) {
            if(!manaError) try {
                if(mana==null) mana=new Mana();
                var armor=p.getEquippedStack(Aspect.SLOTS[Integer.numberOfTrailingZeros(set.mask())]);
                return mana.draw(p,armor,MANA[slot])?"":"需要 "+cost(set.aspect(),slot)+" · 请携带有魔力的石板或戒指";
            } catch(ReflectiveOperationException | LinkageError | ServiceConfigurationError | RuntimeException ex) {
                manaError=true;
                LOG.warn("Botania mana API unavailable",ex);
            }
            return "植物魔法的魔力接口不可用 · 请检查模组版本";
        }
        if(set.aspect()==Aspect.ENGINE) {
            if(!energyError) try {
                if(energy==null) energy=new Energy();
                if(!energy.enabled()) return "通用机械已关闭 FE 转换";
                return energy.draw(p,set,FE[slot])?"":"MekaSuit 储能不足 · 需要 "+cost(set.aspect(),slot);
            } catch(ReflectiveOperationException | LinkageError | ServiceConfigurationError | RuntimeException ex) {
                energyError=true;
                LOG.warn("Mekanism suit energy API unavailable",ex);
            }
            return "MekaSuit 能量接口不可用 · 请检查模组版本";
        }
        return "";
    }

    static int modules(ServerPlayerEntity p,ArmorSet set) {
        if(set.aspect()!=Aspect.ENGINE || moduleError) return 0;
        try {
            if(modules==null) modules=new Modules();
            return modules.read(p,set);
        } catch(ReflectiveOperationException | LinkageError | ServiceConfigurationError | RuntimeException ex) {
            moduleError=true;
            LOG.warn("MekaSuit module bonuses unavailable",ex);
            return 0;
        }
    }
    private static final class Mana {
        private final Object handler;
        private final Method exact;
        Mana() throws ReflectiveOperationException {
            Class<?> api=Class.forName("vazkii.botania.api.mana.ManaItemHandler");
            handler=api.getMethod("instance").invoke(null);
            exact=api.getMethod("requestManaExact",ItemStack.class,PlayerEntity.class,int.class,boolean.class);
        }
        boolean draw(ServerPlayerEntity p,ItemStack armor,int amount) throws ReflectiveOperationException {
            // Botania searches the inventory and equipped accessories atomically.
            return (boolean)exact.invoke(handler,armor,p,amount,true);
        }
    }
    private static final class Modules {
        private final Method enabled;
        private final Object vision,boost,dissipation;
        Modules() throws ReflectiveOperationException {
            Class<?> api=Class.forName("mekanism.common.content.gear.IModuleContainerItem");
            enabled=api.getMethod("isModuleEnabled",ItemStack.class,Class.forName("mekanism.api.providers.IModuleDataProvider"));
            Class<?> registry=Class.forName("mekanism.common.registries.MekanismModules");
            vision=registry.getField("VISION_ENHANCEMENT_UNIT").get(null);
            boost=registry.getField("LOCOMOTIVE_BOOSTING_UNIT").get(null);
            dissipation=registry.getField("LASER_DISSIPATION_UNIT").get(null);
        }
        int read(ServerPlayerEntity p,ArmorSet set) throws ReflectiveOperationException {
            int bits=0;
            for(int i=0;i<4;i++) if(set.includes(i)) {
                var stack=p.getEquippedStack(Aspect.SLOTS[i]);
                if(i==0 && (boolean)enabled.invoke(stack.getItem(),stack,vision)) bits|=VISION;
                if(i==2 && (boolean)enabled.invoke(stack.getItem(),stack,boost)) bits|=BOOST;
                if((bits&DISSIPATION)==0 && (boolean)enabled.invoke(stack.getItem(),stack,dissipation)) bits|=DISSIPATION;
            }
            return bits;
        }
    }

    private static final class Energy {
        private final Object conversion,simulate,execute,manual;
        private final Method enabled,fromFe,container,extract,stored,restore,copy,subtract,zero;
        Energy() throws ReflectiveOperationException {
            Class<?> helper=Class.forName("mekanism.api.energy.IEnergyConversionHelper");
            Class<?> units=Class.forName("mekanism.api.energy.IEnergyConversion");
            Class<?> value=Class.forName("mekanism.api.math.FloatingLong");
            Class<?> cell=Class.forName("mekanism.api.energy.IEnergyContainer");
            Class<?> action=Class.forName("mekanism.api.Action");
            Class<?> automation=Class.forName("mekanism.api.AutomationType");
            conversion=helper.getMethod("feConversion").invoke(helper.getField("INSTANCE").get(null));
            enabled=units.getMethod("isEnabled");
            fromFe=units.getMethod("convertFrom",long.class);
            container=Class.forName("mekanism.common.util.StorageUtils").getMethod("getEnergyContainer",ItemStack.class,int.class);
            simulate=action.getField("SIMULATE").get(null);
            execute=action.getField("EXECUTE").get(null);
            manual=automation.getField("MANUAL").get(null);
            extract=cell.getMethod("extract",value,action,automation);
            stored=cell.getMethod("getEnergy");
            restore=cell.getMethod("setEnergy",value);
            copy=value.getMethod("copy");
            subtract=value.getMethod("subtract",value);
            zero=value.getMethod("isZero");
        }
        boolean enabled() throws ReflectiveOperationException {return (boolean)enabled.invoke(conversion);}

        // Convert once using the installed mod's ratio. Simulate the complete
        // payment first, then commit it on the same server thread using the
        // suit's own MANUAL extraction path, including fractional Joules.
        boolean draw(ServerPlayerEntity p,ArmorSet set,long amount) throws ReflectiveOperationException {
            Object left=fromFe.invoke(conversion,amount);
            if((boolean)zero.invoke(left)) return false;
            Object[] cells=new Object[4],plan=new Object[4],before=new Object[4];
            int n=0;
            for(int i:ArmorSet.PRIORITY) if(set.includes(i)) {
                Object cell=container.invoke(null,p.getEquippedStack(Aspect.SLOTS[i]),0);
                if(cell==null) continue;
                Object part=extract.invoke(cell,left,simulate,manual);
                if((boolean)zero.invoke(part)) continue;
                cells[n]=cell;
                before[n]=copy.invoke(stored.invoke(cell));
                plan[n++]=part;
                left=subtract.invoke(left,part);
                if((boolean)zero.invoke(left)) break;
            }
            if(!(boolean)zero.invoke(left)) return false;
            int touched=0;
            boolean paid=false;
            try {
                for(int i=0;i<n;i++) {
                    touched=i+1;
                    if(!plan[i].equals(extract.invoke(cells[i],plan[i],execute,manual))) return false;
                }
                paid=true;
                return true;
            } finally {
                if(!paid) for(int i=0;i<touched;i++) restore.invoke(cells[i],before[i]);
            }
        }
    }
}
