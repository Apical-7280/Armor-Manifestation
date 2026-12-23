package dev.echo;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.trim.*;
import net.minecraft.registry.RegistryKey;

/** One byte per armor slot. High nibble 0 means no trim, low nibble selects the motif. */
record Trims(int code) {
    static final Trims NONE=new Trims(0);

    enum Inlay {
        REDSTONE(ArmorTrimMaterials.REDSTONE,"红石",0xff3b46,0x831124),
        LAPIS(ArmorTrimMaterials.LAPIS,"青金石",0x588aff,0x133693),
        EMERALD(ArmorTrimMaterials.EMERALD,"绿宝石",0x53f798,0x10774b),
        AMETHYST(ArmorTrimMaterials.AMETHYST,"紫水晶",0xd58aff,0x7635b7),
        DIAMOND(ArmorTrimMaterials.DIAMOND,"钻石",0x94fbff,0x2193b7),
        NETHERITE(ArmorTrimMaterials.NETHERITE,"下界合金",0xb5a1bc,0x241d2a),
        QUARTZ(ArmorTrimMaterials.QUARTZ,"石英",0xfff9ec,0xbca398),
        COPPER(ArmorTrimMaterials.COPPER,"铜",0xff994e,0x98401d),
        IRON(ArmorTrimMaterials.IRON,"铁",0xd5e2f1,0x627587),
        GOLD(ArmorTrimMaterials.GOLD,"金",0xffdb56,0xb87012);

        final RegistryKey<ArmorTrimMaterial> key;
        final String label;
        final int light,dark;
        Inlay(RegistryKey<ArmorTrimMaterial> key,String label,int light,int dark) {
            this.key=key; this.label=label; this.light=light; this.dark=dark;
        }
    }
    enum Motif {
        SENTRY(ArmorTrimPatterns.SENTRY,"哨兵"), DUNE(ArmorTrimPatterns.DUNE,"沙丘"),
        COAST(ArmorTrimPatterns.COAST,"海岸"), WILD(ArmorTrimPatterns.WILD,"荒野"),
        WARD(ArmorTrimPatterns.WARD,"监守"), EYE(ArmorTrimPatterns.EYE,"眼眸"),
        VEX(ArmorTrimPatterns.VEX,"恼鬼"), TIDE(ArmorTrimPatterns.TIDE,"潮汐"),
        SNOUT(ArmorTrimPatterns.SNOUT,"猪鼻"), RIB(ArmorTrimPatterns.RIB,"肋骨"),
        SPIRE(ArmorTrimPatterns.SPIRE,"尖塔"), WAYFINDER(ArmorTrimPatterns.WAYFINDER,"向导"),
        SHAPER(ArmorTrimPatterns.SHAPER,"塑造"), SILENCE(ArmorTrimPatterns.SILENCE,"幽静"),
        RAISER(ArmorTrimPatterns.RAISER,"牧民"), HOST(ArmorTrimPatterns.HOST,"雇主");

        final RegistryKey<ArmorTrimPattern> key;
        final String label;
        Motif(RegistryKey<ArmorTrimPattern> key,String label) {this.key=key; this.label=label;}
    }
    private static final Inlay[] INLAYS=Inlay.values();
    private static final Motif[] MOTIFS=Motif.values();

    static Trims read(PlayerEntity p,ArmorSet set) {
        int result=0;
        for(int i=0;i<4;i++) {
            if(!set.includes(i)) continue;
            var stack=p.getEquippedStack(Aspect.SLOTS[i]);
            if(stack.getSubNbt(ArmorTrim.NBT_KEY)==null) continue;
            var trim=ArmorTrim.getTrim(p.getWorld().getRegistryManager(),stack);
            if(trim.isPresent()) result|=encode(trim.get())<<(8*i);
        }
        return result==0?NONE:new Trims(result);
    }
    private static int encode(ArmorTrim trim) {
        for(Inlay material:INLAYS) if(trim.getMaterial().matchesKey(material.key)) {
            for(Motif pattern:MOTIFS) if(trim.getPattern().matchesKey(pattern.key))
                return ((material.ordinal()+1)<<4) | pattern.ordinal();
        }
        return 0;
    }
    Inlay material(int slot) {
        int id=(code>>>(slot*8+4)) & 15;
        return id==0 || id>INLAYS.length?null:INLAYS[id-1];
    }
    Motif motif(int slot) {return MOTIFS[(code>>>(slot*8)) & 15];}
    int count(Inlay inlay) {
        int n=0;
        if(code!=0) for(int i=0;i<4;i++) if(material(i)==inlay) n++;
        return n;
    }
    int color(int fallback) {
        int most=0,color=fallback;
        if(code!=0) for(int i:ArmorSet.PRIORITY) {
            Inlay inlay=material(i);
            if(inlay==null) continue;
            int n=count(inlay);
            if(n>most) {most=n; color=inlay.light;}
        }
        return color;
    }
    int basicDelay(boolean auto) {return (16-count(Inlay.REDSTONE))*(auto?3:1);}
    int regeneration() {return count(Inlay.LAPIS);}
    int supportPercent() {return 8*count(Inlay.EMERALD);}
    int support(int ticks) {return ticks*(100+supportPercent())/100;}
    float healing(float amount) {return amount*(100+supportPercent())/100f;}
    int rangePercent() {return 6*count(Inlay.AMETHYST);}
    double reach(double base) {return base*(100+rangePercent())/100;}
    String rangeText(int base) {
        double range=reach(base);
        return range==(int)range?Integer.toString((int)range):Double.toString(range);
    }
    int pierce() {return count(Inlay.DIAMOND);}
    int resistancePercent() {return 5*count(Inlay.NETHERITE);}
    int reductionPercent() {return 4*count(Inlay.QUARTZ);}
    int cooldown(int slot,int tier) {
        int ticks=Aspect.DELAY[slot]*(100-tier*8)/100;
        return slot==3?ticks:ticks*(100-reductionPercent())/100;
    }
    int copper() {return count(Inlay.COPPER);}
    int blockPercent() {return 2*count(Inlay.IRON);}
    int killBonus() {return count(Inlay.GOLD);}
}
