package dev.echo;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.PersistentState;

final class Mastery extends PersistentState {
    private final NbtCompound data;
    Mastery(NbtCompound data) {this.data=data;}
    static Mastery get(ServerPlayerEntity p) {
        return p.getServerWorld().getServer().getOverworld().getPersistentStateManager()
            .getOrCreate(Mastery::new,()->new Mastery(new NbtCompound()),"armor_echo");
    }
    int train(ServerPlayerEntity p,Aspect a,int amount) {
        String key=p.getUuidAsString()+"_"+a.name();
        int value=data.getInt(key);
        if(amount>0 && value<120) {
            value=Math.min(120,value+amount);
            data.putInt(key,value);
            markDirty();
        }
        return value;
    }
    @Override public NbtCompound writeNbt(NbtCompound nbt) {return nbt.copyFrom(data);}
}
