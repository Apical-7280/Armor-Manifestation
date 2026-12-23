package dev.echo;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;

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
        "余烬 · 点燃或减速耐火敌人","烬斩 · 点燃单体","熔痕 · 正面扇形灼烧","炉心 · 防火与抗性","红莲 · 烈火震荡"),
    SKY(Items.ELYTRA,EquipmentSlot.CHEST,"鞘翅","天穹旅者",0x9deaff,0x4564ac,14,4,
        "风切 · 推开敌怪","乘风 · 起跳或滑翔加速","破云 · 俯冲落地震荡","羽幕 · 群体缓降疾行","长风航线 · 持续助推滑翔"),
    TIDE(Items.TURTLE_HELMET,EquipmentSlot.HEAD,"海龟壳","潮汐守望",0x54ffd7,0x177e78,15,4,
        "回潮 · 减速并补充氧气","涌泉 · 水流击退","潜流 · 沿视线游冲","深潜 · 群体呼吸与夜视","潮汐庭院 · 回血并推开敌怪"),
    MASK(Items.CARVED_PUMPKIN,EquipmentSlot.HEAD,"雕刻南瓜","无面行者",0xffac43,0x613569,12,4,
        "惊疑 · 削弱敌怪","惊面 · 恐惧驱离","夜行 · 隐身疾行","虚像 · 双重诱饵","百面夜游 · 隐身与群体惊退"),
    RIFT(Items.DRAGON_HEAD,EquipmentSlot.HEAD,"龙首","终末回响",0xe286ff,0x422968,12,5,
        "裂光 · 短暂迟滞","龙息 · 扇形吐息","折跃 · 向前安全位移","星引 · 聚集前方敌怪","终末星核 · 持续牵引爆发"),
    BONE(Items.SKELETON_SKULL,EquipmentSlot.HEAD,"骷髅头颅","白骨射手",0xffefc2,0x7892a0,28,5,
        "追矢 · 射击并标记","骨箭 · 精准标记","穿云 · 48 格远距狙击","警戒 · 自动连射","白骨箭雨 · 齐射敌群"),
    BLIGHT(Items.WITHER_SKELETON_SKULL,EquipmentSlot.HEAD,"凋灵骷髅头颅","凋零使徒",0xafff75,0x434158,10,5,
        "残蚀 · 附加凋零","蚀骨 · 凋零侵蚀","虹吸 · 近距汲取生命","枯甲 · 解毒净蚀与减伤","凋零之环 · 周期汲取生命"),
    FATE(Items.TOTEM_OF_UNDYING,null,"不死图腾","命运守卫",0xffe272,0x34ac82,12,3,
        "祈光 · 命中回复自身","续命 · 治疗最危急友方","洗礼 · 群体净化与灭火","预兆 · 濒危自动急救","代偿 · 群疗并耗图腾救队友"),
    WALL(Items.SHIELD,null,"盾牌","坚城",0x8fc7ff,0x596787,6,5,
        "撞角 · 击退并削弱","盾击 · 震退单体","架势 · 拦截近战并反击","壁垒 · 群体吸收盾","坚城领域 · 友方减伤与截弹"),
    MACHINE("机械动力","精密构造",0xffd165,0xb66b39,14,5,
        "棘轮 · 击退敌怪","飞轮 · 旋转齿轮切割","探臂 · 拾取远处掉落物","协作 · 转动曲柄或辅助施工","超频运转 · 多臂环形连击"),
    GARDEN("植物魔法","苍翠庭园",0x99ffd1,0x387b52,18,4,
        "花刺 · 缓慢并标记","逐花 · 追踪花瓣","缠根 · 藤蔓束缚","花灵 · 定点持续治疗","世界树的祝福 · 群疗与魔力弹幕"),
    ENGINE("通用机械","奇点引擎",0x62f7ff,0x3c5370,30,7,
        "追瞄 · 自动锁定与标记","极光 · 高能激光","脉冲 · 沿视线推进","偏转 · 能量护盾","轨道轰击 · 锁定后垂直打击");

    final ArmorMaterial material;
    final Item item;
    final EquipmentSlot slot;
    final String equipment;
    final String name,basic;
    final int light, shell, range, power;
    final String[] skills;
    static final int[] COST = {10,22,28,55}, DELAY = {32,110,240,500};
    static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    Aspect(ArmorMaterial material,String name,int light,int shell,int range,int power,String basic,String... skills) {
        this(material,null,null,null,name,light,shell,range,power,basic,skills);
    }
    Aspect(Item item,EquipmentSlot slot,String equipment,String name,int light,int shell,int range,int power,String basic,String... skills) {
        this(null,item,slot,equipment,name,light,shell,range,power,basic,skills);
    }
    Aspect(String mod,String name,int light,int shell,int range,int power,String basic,String... skills) {
        this(null,null,null,mod,name,light,shell,range,power,basic,skills);
    }
    Aspect(ArmorMaterial material,Item item,EquipmentSlot slot,String equipment,String name,int light,int shell,int range,int power,String basic,String... skills) {
        this.material=material; this.item=item; this.slot=slot; this.equipment=equipment;
        this.name=name; this.light=light; this.shell=shell;
        this.range=range; this.power=power; this.basic=basic; this.skills=skills;
    }
    static final Aspect[] ALL=values();
    boolean special() {return item!=null;}
    boolean linked() {return material==null && item==null;}
    boolean equipped(PlayerEntity p) {
        if(linked()) return LinkedEquipment.find(p,this).allows(0);
        if(!special()) return false;
        if(slot==null) return p.getMainHandStack().isOf(item) || p.getOffHandStack().isOf(item);
        ItemStack stack=p.getEquippedStack(slot);
        return stack.isOf(item) && (this!=SKY || ElytraItem.isUsable(stack));
    }
    String location() {return slot==null?"主手或副手":slot==EquipmentSlot.CHEST?"胸部":"头部";}
    static Aspect piece(ItemStack stack,EquipmentSlot slot) {
        if(stack.isEmpty() || !(stack.getItem() instanceof ArmorItem armor) || armor.getSlotType()!=slot) return null;
        // Modded wearables can reuse vanilla materials, e.g. a netherite backtank.
        // They must not also count as pieces of a vanilla armor set.
        if(!Registries.ITEM.getId(armor).getNamespace().equals("minecraft")) return null;
        for(Aspect a:ALL) if(a.material!=null && armor.getMaterial()==a.material) return a;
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
            default -> equipment;
        };
    }
    static int tier(int xp) { return xp>=120 ? 2 : xp>=30 ? 1 : 0; }
    static String progress(int xp) {
        return xp>=120 ? "Ⅲ  完全觉醒" : xp>=30 ? "Ⅱ  "+xp+"/120" : "Ⅰ  "+xp+"/30";
    }
}
