package dev.echo;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.*;

enum Aspect {
    LEAF(ArmorMaterials.LEATHER, "荒野之息", 0x55edab, 0x95603b, 13, 4,
        "追猎 · 标记敌人并加速","风矢 · 标记猎物","逐风 · 向前跃步","夜猎 · 夜视与感知","森之歌 · 群体再生与疾行"),
    CHAIN(ArmorMaterials.CHAIN, "禁锢裁决", 0xbb9cff, 0x716d9c, 10, 4,
        "绊索 · 短暂减速","钩锁 · 拉近单体","缚足 · 范围重缓速","环锁 · 抗性、击退与虚弱","天牢 · 群体禁锢与压制"),
    IRON(ArmorMaterials.IRON, "钢铁意志", 0xff9942, 0xd8dccc, 5, 6,
        "挑拳 · 击飞敌人","连拳 · 两段重击","碎地 · 震飞近敌","铁壁 · 抗性与护盾","巨神落 · 环形重锤"),
    GOLD(ArmorMaterials.GOLD, "黄金律令", 0xffed82, 0xffb423, 10, 4,
        "征收 · 虚弱并额外回 2 SP","裁光 · 削弱单体","赐福 · 群体急迫与疾行","金箔 · 群体护盾","圣域 · 群体治疗与抗性"),
    GEM(ArmorMaterials.DIAMOND, "永恒棱镜", 0x64f6ff, 0x219ec8, 22, 6,
        "散射 · 弹射或减速单敌","光针 · 远程狙击","折射 · 连锁三目标","镜盾 · 清除附近敌箭","万华 · 多目标光束"),
    ASH(ArmorMaterials.NETHERITE, "熔毁君主", 0xff5346, 0x68506e, 6, 6,
        "余烬 · 点燃或减速耐火敌人","烬斩 · 点燃单体","熔痕 · 正面扇形灼烧","炉心 · 防火与抗性","红莲 · 烈火震荡");

    final ArmorMaterial material;
    final String name,basic;
    final int light, shell, range, power;
    final String[] skills;
    static final int[] COST = {10,22,28,55}, DELAY = {32,110,240,500};
    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    Aspect(ArmorMaterial material,String name,int light,int shell,int range,int power,String basic,String... skills) {
        this.material=material; this.name=name; this.light=light; this.shell=shell;
        this.range=range; this.power=power; this.basic=basic; this.skills=skills;
    }
    private static final Aspect[] ALL=values();
    static Aspect piece(ItemStack stack,EquipmentSlot slot) {
        if(stack.isEmpty() || !(stack.getItem() instanceof ArmorItem armor) || armor.getSlotType()!=slot) return null;
        for(Aspect a:ALL) if(armor.getMaterial()==a.material) return a;
        return null;
    }
    String armorName() {
        return switch(this) {
            case LEAF -> "皮革";
            case CHAIN -> "锁链";
            case IRON -> "铁";
            case GOLD -> "金";
            case GEM -> "钻石";
            case ASH -> "下界合金";
        };
    }
    static int tier(int xp) { return xp>=120 ? 2 : xp>=30 ? 1 : 0; }
    static String progress(int xp) {
        return xp>=120 ? "Ⅲ  完全觉醒" : xp>=30 ? "Ⅱ  "+xp+"/120" : "Ⅰ  "+xp+"/30";
    }
}
