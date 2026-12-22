package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.Parc;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Données d'un support : orientation et liaisons. Le circuit est une chaîne : chaque support connaît le suivant
 * (next) et le précédent (prev). Le tronçon A→B est stocké et dessiné par A.
 */
public class AnchorBlockEntity extends BlockEntity {
    /** Degrés. yaw comme Minecraft ; pitch > 0 = le rail monte ; roll = dévers. */
    public float yaw, pitch, roll;
    public BlockPos next, prev;
    /** Aiguillage : deuxième départ / deuxième arrivée, et laquelle des deux voies est ouverte. */
    public BlockPos nextAlt, prevAlt;
    public boolean altOut, altIn;
    /** Le tronçon qui part de ce support porte une chaîne de montée. */
    public boolean chain;
    public TrackType type = TrackType.PARCOURS;
    /** Couleur RVB du tronçon (rouge par défaut). */
    public int color = 0xC8202A;
    /** Rail de station : secondes d'arrêt avant le départ automatique. */
    public int wait = 10;
    /** Le tronçon qui part de ce support est un looping (taille : rayon en blocs, 0 = automatique). */
    public boolean loop;
    /** Chaîne de ce tronçon : false = chaîne de montée (tracte), true = booster (accélère le train). */
    public boolean boost;
    public int loopSize;
    /** Bloc qui contient le point du rail : c'est contre lui qu'on pose un moteur de chaîne. */
    public BlockPos railBlock() { return BlockPos.containing(railPoint()); }

    /** Support dont le tronçon sortant contient ce support : lui-même s'il a un suivant, sinon son précédent (pour régler un looping depuis l'arrivée). */
    public AnchorBlockEntity loopOwner() {
        if (next != null) return this;
        if (prev != null && level != null && level.getBlockEntity(prev) instanceof AnchorBlockEntity p && worldPosition.equals(p.next)) return p;
        return null;
    }

    /** Premier support du dépôt qui contient ce support : deux tronçons de dépôt à la suite font un seul dépôt. */
    AnchorBlockEntity depotStart() {
        AnchorBlockEntity a = this;
        for (int i = 0; i < 64 && a.prev != null && level.getBlockEntity(a.prev) instanceof AnchorBlockEntity p && p != this && p.type.isDepot(); i++) a = p;
        return a;
    }

    /** Distance entre le centre des rails et la poutre qui les porte (un collier tient la poutre). */
    public static final double SPINE = 0.42;

    public AnchorBlockEntity(BlockPos pos, BlockState state) { super(Parc.ANCHOR_BE, pos, state); }

    public Vec3 forward() {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    public Vec3 up() {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch), r = Math.toRadians(roll);
        Vec3 up = new Vec3(Math.sin(y) * Math.sin(p), Math.cos(p), -Math.cos(y) * Math.sin(p));
        Vec3 f = forward();
        return up.scale(Math.cos(r)).add(f.cross(up).scale(Math.sin(r)));
    }

    /** Point du rail : un bloc au-dessus du centre du support (en dessous si le rail est à l'envers). */
    public Vec3 railPoint() { return getBlockState().getBlock() instanceof AnchorBlock a && a.clamp ? Vec3.atCenterOf(worldPosition).add(up().scale(SPINE)) : Vec3.atCenterOf(worldPosition).add(up()); }

    public void setOrientation(float yaw, float pitch, float roll) {
        this.yaw = ((yaw % 360) + 360) % 360;
        this.pitch = (float) CurveMath.diff(pitch, 0); // ±180 : à l'envers dans un looping
        this.roll = Math.max(-90, Math.min(90, roll));
        sync();
    }

    public BlockPos activeNext() { return nextAlt != null && (altOut || next == null) ? nextAlt : next; }

    public BlockPos activePrev() { return prevAlt != null && (altIn || prev == null) ? prevAlt : prev; }

    public boolean linked() { return next != null || prev != null || nextAlt != null || prevAlt != null; }

    /** Oublie toute liaison vers pos (l'autre support a coupé ses rails). */
    void unlink(BlockPos pos) {
        if (pos.equals(next)) { next = null; chain = false; loop = false; }
        if (pos.equals(nextAlt)) nextAlt = null;
        if (pos.equals(prev)) prev = null;
        if (pos.equals(prevAlt)) prevAlt = null;
        sync();
    }

    /** Géométrie déjà calculée du rail (client, voir TrackRenderer). */
    public Object renderCache;

    /** Tous les supports chargés (pour viser un rail). */
    public static final java.util.Set<AnchorBlockEntity> ALL = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    @Override public void setLevel(net.minecraft.world.level.Level l) { super.setLevel(l); ALL.add(this); }

    @Override public void setRemoved() { super.setRemoved(); ALL.remove(this); }

    /** Coupe le tronçon entre ce support et l'autre. */
    public void disconnect(BlockPos other) {
        if (level != null && level.getBlockEntity(other) instanceof AnchorBlockEntity o) { o.unlink(worldPosition); o.sync(); }
        unlink(other);
    }

    public void disconnectAll() {
        if (level == null) return;
        for (BlockPos other : new BlockPos[] { next, nextAlt, prev, prevAlt })
            if (other != null && level.getBlockEntity(other) instanceof AnchorBlockEntity o) o.unlink(worldPosition);
        next = prev = nextAlt = prevAlt = null;
        altOut = altIn = false;
        loop = false;
        chain = false;
    }

    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        tag.putFloat("Yaw", yaw); tag.putFloat("Pitch", pitch); tag.putFloat("Roll", roll);
        if (next != null) tag.put("Next", NbtUtils.writeBlockPos(next));
        if (prev != null) tag.put("Prev", NbtUtils.writeBlockPos(prev));
        tag.putBoolean("Chain", chain);
        if (nextAlt != null) tag.put("NextAlt", NbtUtils.writeBlockPos(nextAlt));
        if (prevAlt != null) tag.put("PrevAlt", NbtUtils.writeBlockPos(prevAlt));
        tag.putBoolean("AltOut", altOut);
        tag.putBoolean("AltIn", altIn);
        tag.putString("Type", type.name());
        tag.putInt("Color", color);
        tag.putInt("Wait", wait);
        tag.putBoolean("Loop", loop);
        tag.putBoolean("Boost", boost);
        tag.putInt("LoopSize", loopSize);
    }

    @Override public void load(CompoundTag tag) {
        yaw = tag.getFloat("Yaw"); pitch = tag.getFloat("Pitch"); roll = tag.getFloat("Roll");
        next = tag.contains("Next") ? NbtUtils.readBlockPos(tag.getCompound("Next")) : null;
        prev = tag.contains("Prev") ? NbtUtils.readBlockPos(tag.getCompound("Prev")) : null;
        chain = tag.getBoolean("Chain");
        nextAlt = tag.contains("NextAlt") ? NbtUtils.readBlockPos(tag.getCompound("NextAlt")) : null;
        prevAlt = tag.contains("PrevAlt") ? NbtUtils.readBlockPos(tag.getCompound("PrevAlt")) : null;
        altOut = tag.getBoolean("AltOut");
        altIn = tag.getBoolean("AltIn");
        try { type = TrackType.valueOf(tag.getString("Type")); } catch (IllegalArgumentException e) { type = TrackType.PARCOURS; }
        if (tag.contains("Color")) color = tag.getInt("Color");
        if (tag.contains("Wait")) wait = tag.getInt("Wait");
        loop = tag.getBoolean("Loop");
        boost = tag.getBoolean("Boost");
        loopSize = tag.getInt("LoopSize");
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
