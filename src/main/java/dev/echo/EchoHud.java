package dev.echo;

import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import static dev.echo.EchoClient.*;

final class EchoHud {
    private static final int TEXT=0xfff3f7ff, SOFT=0xffcbd7e8, DIM=0xff939fb5, LOW=0xffffa38b;
    private record Row(String text,int color) {}

    static List<String> bonuses(View v) {
        var g=v.gear;
        List<String> lines=new ArrayList<>();
        if(g.protection()>0) lines.add("保护 "+g.protection()+"  近战格挡 +"+g.blockPercent()+"% · 间隔 1 秒");
        if(g.fire()>0) lines.add("火焰保护 "+g.fire()+"  命中为自己灭火 · 间隔 "+g.quenchTicks()/20f+" 秒");
        if(g.blast()>0) lines.add("爆炸保护 "+g.blast()+"  冲击波 +"+g.shockPercent()+"% · "+key(2)+" 溅射");
        if(g.projectile()>0) lines.add("弹射物保护 "+g.projectile()+"  拦截敌怪投射物 "+g.interceptPercent()+"%");
        if(g.thorns()>0) lines.add("荆棘 "+g.thorns()+"  受击反击 "+g.counterDamage()+" 伤害 · 间隔 2 秒");
        if(g.unbreaking()>0) lines.add("耐久 "+g.unbreaking()+"  SP 消耗 −"+g.discountPercent()+"% · 向下取整");
        if(g.mending()>0) lines.add("经验修补 "+g.mending()+"  每拾取一颗经验球 +"+g.mending()+" SP");
        if(g.feather()>0) lines.add("摔落缓冲 "+g.feather()+"  空中伤害 +"+g.airPercent()+"% · 下落 2 格震地");
        if(g.depth()>0 && !v.set.allows(1)) lines.add("深海探索者 "+g.depth()+"  3 件解锁水下突进");
        else if(g.depth()>0) {
            int t=v.diveDelay-(clock-v.last);
            String sneak=MinecraftClient.getInstance().options.sneakKey.getBoundKeyLocalizedText().getString();
            lines.add("深海探索者 "+g.depth()+"  水下 "+sneak+"+"+key(3)+" 突进"+(t>0?" · "+((t+19)/20)+"s":""));
        }
        if(g.soul()>0) lines.add("灵魂疾行 "+g.soul()+"  移速 +"+g.speedPercent()+"% · 灵魂残影");
        if(g.frost()>0) lines.add("冰霜行者 "+g.frost()+"  普攻与 "+key(2)+" 冰冻 "+g.frost()+" 秒");
        return lines;
    }

    private static String benefit(Trims trims,Trims.Inlay material) {
        return switch(material) {
            case REDSTONE -> "协同间隔 "+trims.basicDelay(false)/20f+"s · 自主 "+trims.basicDelay(true)/20f+"s";
            case LAPIS -> "每秒额外回复 "+trims.regeneration()+" SP";
            case EMERALD -> "增益时长和直接治疗 +"+trims.supportPercent()+"%";
            case AMETHYST -> "技能范围 +"+trims.rangePercent()+"%";
            case DIAMOND -> key(2)+" 穿透至多 "+trims.pierce()+" 个额外目标";
            case NETHERITE -> "抗击退 +"+trims.resistancePercent()+"%";
            case QUARTZ -> "前三招冷却 −"+trims.reductionPercent()+"%";
            case COPPER -> "普攻与 "+key(2)+" 导电 "+(1+trims.copper()*.5f)+" 伤害";
            case IRON -> "近战格挡 +"+trims.blockPercent()+"%";
            case GOLD -> "击杀额外回复 "+trims.killBonus()+" SP";
        };
    }
    private static List<Row> gearRows(View v,int accent) {
        List<Row> rows=new ArrayList<>();
        var trims=v.trims;
        rows.add(new Row(trims.code()==0?"纹饰  未镶嵌":"纹饰  ·  每件分别生效",accent));
        if(trims.code()!=0) {
            var names=new StringJoiner("   ");
            int named=0;
            for(int i=0;i<4;i++) if(trims.material(i)!=null) {
                names.add(ArmorSet.SLOT_NAMES[i]+"·"+trims.motif(i).label+" / "+trims.material(i).label);
                if(++named%2==0) {
                    rows.add(new Row(names.toString(),SOFT));
                    names=new StringJoiner("   ");
                }
            }
            if(names.length()>0) rows.add(new Row(names.toString(),SOFT));
            for(Trims.Inlay inlay:Trims.Inlay.values()) {
                int count=trims.count(inlay);
                if(count>0) rows.add(new Row(inlay.label+" ×"+count+"  "+benefit(trims,inlay),0xff000000|inlay.light));
            }
        }
        var enchants=bonuses(v);
        rows.add(new Row(enchants.isEmpty()?"附魔  暂无联动":"附魔  ·  同名等级合计",accent));
        for(String line:enchants) rows.add(new Row(line,0xffd6e8fa));
        return rows;
    }
    private static String resource(Aspect a,int slot) {
        String cost=LinkedResources.cost(a,slot);
        return cost.isEmpty()?"":"  −"+cost;
    }
    private static Row skill(View v,int i,boolean dive) {
        String name=dive?"突进 · 水下沿视线冲刺":v.a.skills[i];
        String label=key(i+2)+" ";
        if(!v.set.allows(i)) {
            String need=ArmorSet.required(i)+"件";
            return new Row(label+(detail?name+"  ·  需要 "+need:need),DIM);
        }
        int cost=dive?0:v.gear.cost(i);
        int t=Math.max(0,(dive?v.diveDelay:v.cd[i])-(clock-v.last));
        int active=v.remaining(i);
        String state=v.a==Aspect.ENGINE && i==2?"×"+v.charges+" ":"";
        if(active>0 && !detail)
            return new Row(label+name.substring(0,name.indexOf(' '))+" "+state+((active+19)/20)+"s",0xff000000|v.a.light);
        if(t>0) label+=(t+19)/20+"s  ";
        if(detail) label+=name+(dive?"  0 SP":"  −"+cost+" SP"+resource(v.a,i));
        else if(t==0) label+=name.substring(0,name.indexOf(' '));
        if(active>0) return new Row(label+"  生效 "+state+((active+19)/20)+"s",0xff000000|v.a.light);
        return new Row(label,t>0?DIM:v.sp<cost?LOW:TEXT);
    }
    private static String pieces(ArmorSet set) {
        if(set.special()) return set.aspect().equipment+"  ·  "+set.aspect().location()+"  ·  "+set.stage();
        StringJoiner slots=new StringJoiner(" ");
        for(int i=0;i<4;i++) if(set.includes(i)) slots.add(ArmorSet.SLOT_NAMES[i]);
        return (set.linked()?LinkedEquipment.label(set):set.aspect().armorName()+"甲")+"  "+slots+"   ·   "+set.stage();
    }
    private static List<Row> linkedRows(ArmorSet set,View v,int accent) {
        var rows=new ArrayList<Row>();
        Aspect a=set.aspect();
        rows.add(new Row(a.equipment+"  ·  "+LinkedEquipment.label(set),accent));
        if(a==Aspect.MACHINE) {
            rows.add(new Row(key(3)+" 拾取 16 格内的掉落物",SOFT));
            rows.add(new Row(key(4)+" 主手留空转动手摇曲柄 · 双手留空潜行反转",SOFT));
            rows.add(new Row("潜行 + "+key(4)+" 手持工具挖掘或手持方块铺设 · 最多 3 格",LOW));
        } else {
            rows.add(new Row("自主攻击每次 "+LinkedResources.cost(a,LinkedResources.AUTO)+" · 资源不足时自动关闭",SOFT));
            if(a==Aspect.GARDEN) {
                rows.add(new Row("花灵治疗半径 "+(6+set.variant())+" 格 · 世界树每轮至多 "+(3+set.variant())+" 个目标",SOFT));
                rows.add(new Row(switch(set.variant()) {
                    case 1 -> "源质钢 · 逐花附加虚弱";
                    case 2 -> "泰拉钢 · 逐花附加虚弱并回复自身生命";
                    default -> "魔钢 · 携带储存魔力的石板或戒指";
                },accent));
            } else {
                rows.add(new Row("能量从穿戴的 MekaSuit 部件中合计扣除",SOFT));
                if(v!=null) {
                    if(v.modules==0) rows.add(new Row("暂无启用的联动模块",DIM));
                    if((v.modules&LinkedResources.VISION)!=0) rows.add(new Row("视觉增强 · 激光、自动锁定和轰击射程 +8 格",accent));
                    if((v.modules&LinkedResources.BOOST)!=0) rows.add(new Row("机动强化 · 推进速度提高",accent));
                    if((v.modules&LinkedResources.DISSIPATION)!=0) rows.add(new Row("激光消散 · 偏转额外抵挡一次攻击",accent));
                }
            }
        }
        return rows;
    }
    private static List<Row> specialRows(Aspect a,int accent) {
        var rows=new ArrayList<Row>();
        rows.add(new Row("单件能力  ·  "+a.equipment,accent));
        String hint=switch(a) {
            case SKY -> key(2)+" 起跳后按跳跃键滑翔 · "+key(3)+" 俯冲 3 秒内落地震荡";
            case TIDE -> key(3)+" 入水后沿视线游冲 · "+key(4)+" 为 8 格内友方补氧";
            case MASK -> key(4)+" 在原地留下两道诱饵 · 远离 16 格后消散";
            case RIFT -> key(3)+" 水平折跃至多 8 格 · "+key(5)+" 星核 5 秒后爆发";
            case BONE -> key(3)+" 狙击随距离增伤 · "+key(4)+" 每秒自动瞄准一次";
            case BLIGHT -> key(3)+" 与 "+key(5)+" 汲取 6 格内敌怪损失的生命";
            case FATE -> key(4)+" 生命值 ≤ 40% 时急救 · "+key(5)+" 救援限 8 格内同队玩家";
            case WALL -> key(3)+" 拦下一次近战并反击 · "+key(5)+" 保护 6 格内友方";
            default -> throw new IllegalArgumentException();
        };
        rows.add(new Row(hint,SOFT));
        if(a==Aspect.FATE) rows.add(new Row("代偿触发将消耗手中 1 个图腾 · 队友自带图腾优先",LOW));
        return rows;
    }
    private static int width(TextRenderer font,List<Row> rows) {
        int width=0;
        for(Row row:rows) width=Math.max(width,font.getWidth(row.text));
        return width;
    }
    private static void lines(DrawContext d,TextRenderer font,List<Row> rows,int x,int y) {
        for(Row row:rows) {
            d.drawTextWithShadow(font,row.text,x,y,row.color);
            y+=12;
        }
    }

    static void draw(DrawContext d) {
        var client=MinecraftClient.getInstance();
        var p=client.player;
        if(p==null || !p.isAlive() || p.isSpectator() || client.options.hudHidden || client.options.debugEnabled) return;
        View v=views.get(p.getId());
        if(v==null && !detail) return;
        var font=client.textRenderer;
        var set=v==null?ArmorSet.resolve(p,preferred):v.set;
        int accent=set.aspect()==null?SOFT:0xff000000|set.aspect().light;
        String title=set.aspect()==null?"甲胄回响":set.aspect().name+"  "+(set.single()?"单件":set.pieces()+"/4");
        String mode=v==null?"未召唤":key(1)+" "+(v.auto?"自主":"手动");
        List<Row> left=new ArrayList<>(),right=List.of();
        int top=v==null?17:28;
        if(v==null && (set.special() || set.linked())) {
            left.add(new Row(pieces(set),accent));
            for(int i=0;i<4;i++) {
                String info=set.allows(i)?"   −"+Aspect.COST[i]+" SP"+resource(set.aspect(),i):"   需要 "+ArmorSet.required(i)+" 件";
                left.add(new Row(key(i+2)+"  "+set.aspect().skills[i]+info,set.allows(i)?TEXT:DIM));
            }
            left.add(new Row("普攻  "+set.aspect().basic,SOFT));
            left.add(new Row((set.allows(0)?key(0)+" 召唤":"需要两件同材质盔甲")+"    "+key(6)+" 折叠",accent));
            right=set.linked()?linkedRows(set,null,accent):specialRows(set.aspect(),accent);
        } else if(v==null) {
            if(set.aspect()!=null) {
                left.add(new Row(pieces(set),accent));
                left.add(new Row("穿戴被动  "+set.passive().label,TEXT));
            } else left.add(new Row("穿戴一件原版盔甲以获得被动",TEXT));
            left.add(new Row("2 件  局部显现 · "+key(2)+" 与普攻",set.allows(0)?TEXT:DIM));
            left.add(new Row("3 件  完整显现 · "+key(3)+"、"+key(4),set.allows(1)?TEXT:DIM));
            left.add(new Row("4 件  完整共鸣 · "+key(5),set.allows(3)?TEXT:DIM));
            if(set.aspect()==null) left.add(new Row("也可装备鞘翅、海龟壳、特殊头饰、盾牌或图腾",SOFT));
            if(set.aspect()==null) for(Aspect a:LinkedEquipment.ENABLED)
                left.add(new Row(a.equipment+"  ·  "+a.name,0xff000000|a.light));
            left.add(new Row((set.allows(0)?key(0)+" 召唤":"需要两件同材质盔甲")+"    "+key(6)+" 折叠",accent));
        } else {
            title+="  "+Aspect.progress(v.xp);
            boolean dive=v.set.allows(1) && v.gear.depth()>0 && p.isSneaking() && p.isSubmergedInWater() && !p.hasVehicle();
            if(detail) left.add(new Row(pieces(set)+(set.vanillaArmor()?"   "+set.passive().label:""),SOFT));
            for(int i=0;i<4;i++) left.add(skill(v,i,i==1 && dive));
            if(detail) {
                left.add(new Row("普攻  "+v.a.basic,accent));
                left.add(new Row("回能  近战 +5  自主 +3  击杀 +"+(12+v.trims.killBonus())+"  静蹲加速",SOFT));
                int range=v.a.range+((v.modules&LinkedResources.VISION)!=0?8:0);
                left.add(new Row(key(0)+" 收回   "+key(6)+" 折叠   自主射程 "+v.trims.rangeText(range)+" 格",accent));
                right=set.linked()?linkedRows(set,v,accent):set.special()?specialRows(v.a,accent):gearRows(v,accent);
            }
        }
        if(detail) {
            var options=ArmorSet.candidates(p);
            if(options.size()>1) {
                int next=(options.indexOf(set.aspect())+1)%options.size();
                left.add(new Row(key(7)+" 切换至 "+options.get(next).name+"   ·   "+options.size()+" 个可选"+
                    (v!=null?"   ·   将收回当前替身":""),accent));
            }
        }
        int firstWidth=Math.max(font.getWidth(title)+font.getWidth(mode)+22,detail?width(font,left)+14:170);
        int compactText=0;
        if(!detail) {
            for(Row row:left) compactText+=font.getWidth(row.text);
            firstWidth=Math.max(firstWidth,compactText+36);
        }
        int secondWidth=width(font,right)+14;
        int height=detail?top+(left.size()+right.size())*12+7:43;
        int w=Math.max(firstWidth,secondWidth);
        // Place equipment beside skills when a tall list would otherwise shrink
        // the text on a short, wide viewport.
        boolean split=!right.isEmpty() && height>d.getScaledWindowHeight()-18 &&
            (firstWidth+secondWidth)/(float)d.getScaledWindowWidth()<height/(float)d.getScaledWindowHeight();
        if(split) {
            w=firstWidth+secondWidth;
            height=Math.max(top+left.size()*12,4+right.size()*12)+6;
        } else firstWidth=w;
        float scale=Math.min(1,Math.min((d.getScaledWindowHeight()-14f)/height,(d.getScaledWindowWidth()-14f)/w));
        var matrix=d.getMatrices();
        matrix.push();
        matrix.translate(7,7,0);
        matrix.scale(scale,scale,1);
        d.fill(0,0,w,height,0xc3090e1e);
        d.fill(0,0,2,height,accent);
        d.drawTextWithShadow(font,title,7,4,accent);
        d.drawTextWithShadow(font,mode,firstWidth-7-font.getWidth(mode),4,TEXT);
        if(v!=null) {
            int bar=firstWidth-54;
            d.fill(7,18,7+bar,22,0xff344052);
            d.fill(7,18,7+bar*v.sp/100,22,accent);
            d.drawTextWithShadow(font,"SP "+v.sp,firstWidth-40,16,SOFT);
        }
        if(detail) {
            lines(d,font,left,7,top);
            if(split) {
                d.fill(firstWidth,4,firstWidth+1,height-4,0x66596b86);
                lines(d,font,right,firstWidth+7,5);
            } else if(!right.isEmpty()) {
                int y=top+left.size()*12;
                d.fill(7,y-1,w-7,y,0x66596b86);
                lines(d,font,right,7,y+3);
            }
        } else {
            int x=7,gap=(firstWidth-14-compactText)/3;
            for(Row row:left) {
                d.drawTextWithShadow(font,row.text,x,top,row.color);
                x+=gap+font.getWidth(row.text);
            }
        }
        matrix.pop();
    }
}
