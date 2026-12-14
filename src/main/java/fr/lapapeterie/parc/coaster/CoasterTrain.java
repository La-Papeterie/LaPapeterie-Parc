package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.Parc;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Train de montagnes russes : wagons de 4 places, assemblés un par un au dépôt, qui suivent le circuit à la gravité.
 * État : tronçon de tête (support de départ), distance parcourue sur ce tronçon, vitesse (blocs/tick, > 0 vers le support suivant).
 * Le serveur calcule la physique ; le client recalcule la position des wagons à partir de l'état synchronisé.
 */
public class CoasterTrain extends Entity {
    public static final double SPACING = 2.0;
    public static final int MAX_CARS = 8;
    /** Code d'un wagon dans la composition : tête (avec le nez) ou wagon normal. */
    public static final char HEAD = 'T', CAR = 'W';
    static final double GRAVITY = 0.03, FRICTION = 0.999, MAX_SPEED = 3.0;
    static final double SLOW_SPEED = 0.2, LAUNCH_SPEED = 0.25;
    static final double BRAKE = 0.015, STATION_BRAKE = 0.015;
    private static final int MANUAL = 1, ESTOP = 2, CHAIN = 4;
    /** Places dans un wagon : (côté, avance) en blocs depuis le centre du wagon. */
    static final double[][] SEATS = { { -0.25, 0.25 }, { 0.25, 0.25 }, { -0.25, -0.45 }, { 0.25, -0.45 } };

    static final EntityDataAccessor<BlockPos> SEG = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.BLOCK_POS);
    /** Support d'arrivée du tronçon (un aiguillage a deux départs). */
    static final EntityDataAccessor<BlockPos> SEG_END = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.BLOCK_POS);
    static final EntityDataAccessor<Float> DIST = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.FLOAT);
    /** Composition, de l'avant vers l'arrière : un caractère par wagon (HEAD ou CAR). */
    static final EntityDataAccessor<String> CARS = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.STRING);
    /** Place de chaque passager : clé = id d'entité, valeur = numéro de place (wagon * 4 + place). */
    static final EntityDataAccessor<CompoundTag> SEATING = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.COMPOUND_TAG);
    static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.BYTE);
    /** Départ donné (serveur) : le train quitte la gare. */
    boolean dispatched;
    /** Ticks passés à l'arrêt en gare. */
    int waited;
    /** Position suivie par le client : il avance seul à chaque tick et se recale en douceur sur le serveur. */
    BlockPos clientSeg, clientEnd;
    double clientDist;
    boolean fresh;

    /** Repères des wagons (tick courant et précédent), pour le rendu et les passagers. */
    public TrackSegment.Frame[] frames, prevFrames;

    public CoasterTrain(EntityType<?> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }

    public CoasterTrain(Level level, BlockPos seg, double dist, String cars) {
        this(Parc.TRAIN_TYPE, level);
        entityData.set(SEG, seg);
        if (level.getBlockEntity(seg) instanceof AnchorBlockEntity a && a.activeNext() != null) entityData.set(SEG_END, a.activeNext());
        entityData.set(DIST, (float) dist);
        entityData.set(CARS, cars);
        updateFrames();
        prevFrames = frames;
    }

    public String composition() { return entityData.get(CARS).isEmpty() ? String.valueOf(HEAD) : entityData.get(CARS); }

    public int cars() { return composition().length(); }

    /** Train arrêté sur un rail de dépôt : on peut y accrocher des wagons. */
    public boolean inDepot() {
        if (Math.abs(entityData.get(SPEED)) > 0.01) return false;
        AnchorBlockEntity a = anchorUnder(entityData.get(DIST));
        return a != null && a.type == TrackType.DEPOT;
    }

    /** Accroche un wagon à l'arrière : le train avance d'une longueur de wagon pour lui faire de la place. */
    public boolean addCar(char code) {
        if (cars() >= MAX_CARS) return false;
        entityData.set(CARS, composition() + code);
        entityData.set(DIST, entityData.get(DIST) + (float) SPACING);
        return true;
    }

    @Override protected void defineSynchedData() {
        entityData.define(SEG, BlockPos.ZERO);
        entityData.define(SEG_END, BlockPos.ZERO);
        entityData.define(DIST, 0F);
        entityData.define(SPEED, 0F);
        entityData.define(FLAGS, (byte) 0);
        entityData.define(CARS, String.valueOf(HEAD));
        entityData.define(SEATING, new CompoundTag());
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) follow();
        else physics();
        prevFrames = frames;
        updateFrames();
        if (prevFrames == null || prevFrames.length != frames.length) prevFrames = frames;
        if (frames.length > 0 && frames[0] != null) setPos(frames[0].pos());
    }

    /** Repère à la distance d depuis le début du tronçon seg (d peut déborder sur les tronçons voisins). */
    TrackSegment.Frame locate(double d) {
        TrackSegment s = head();
        for (int guard = 0; s != null && guard < 64; guard++) {
            if (d < 0 && s.a.activePrev() != null) {
                TrackSegment p = s.preceding(level());
                if (p == null) break;
                d += p.length; s = p;
            } else if (d > s.length) {
                TrackSegment n = s.following(level());
                if (n == null) break;
                d -= s.length; s = n;
            } else break;
        }
        return s == null ? null : s.at(d);
    }

    void updateFrames() {
        int n = cars();
        TrackSegment.Frame[] f = new TrackSegment.Frame[n];
        double d = dist();
        for (int i = 0; i < n; i++) {
            f[i] = locate(d - i * SPACING);
            if (f[i] == null) f[i] = i > 0 && f[i - 1] != null ? f[i - 1] : new TrackSegment.Frame(position(), new Vec3(0, 0, 1), new Vec3(0, 1, 0));
        }
        frames = f;
    }

    /** Support de départ du tronçon où se trouve le wagon i (pour la montée, le frein, la gare). */
    AnchorBlockEntity anchorUnder(double d) {
        TrackSegment s = head();
        for (int guard = 0; s != null && d < 0 && s.a.activePrev() != null && guard < 64; guard++) {
            TrackSegment p = s.preceding(level());
            if (p == null) break;
            d += p.length; s = p;
        }
        return s == null ? null : s.a;
    }

    /** Tronçon où se trouve l'avant du train. */
    TrackSegment head() {
        return level().isClientSide && clientSeg != null ? TrackSegment.of(level(), clientSeg, clientEnd)
                : TrackSegment.of(level(), entityData.get(SEG), entityData.get(SEG_END));
    }

    double dist() { return level().isClientSide && clientSeg != null ? clientDist : entityData.get(DIST); }

    public float speed() { return entityData.get(SPEED); }
    public boolean manual() { return flag(MANUAL); }
    public boolean stopped() { return flag(ESTOP); }
    public boolean onChain() { return flag(CHAIN); }
    private boolean flag(int bit) { return (entityData.get(FLAGS) & bit) != 0; }
    private void flag(int bit, boolean on) {
        int f = entityData.get(FLAGS);
        entityData.set(FLAGS, (byte) (on ? f | bit : f & ~bit));
    }
    public void setManual(boolean on) { flag(MANUAL, on); waited = 0; }
    public void setStopped(boolean on) { flag(ESTOP, on); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DIST.equals(key) || SEG.equals(key)) fresh = true;
    }

    /** Position sur le circuit ; blocked : bout de voie atteint. */
    record At(TrackSegment s, double d, boolean blocked) {}

    /** Ramène la distance d dans un tronçon, en passant par les voies ouvertes. */
    At walk(TrackSegment s, double d) {
        for (int guard = 0; guard < 64; guard++) {
            if (d > s.length) {
                TrackSegment n = s.following(level());
                if (n == null) return new At(s, s.length, true);
                // convergence : l'aiguillage prend la voie d'où vient le train, pour que les wagons suivants la suivent
                if (!level().isClientSide && s.b.prevAlt != null && s.b.altIn != s.a.getBlockPos().equals(s.b.prevAlt)) {
                    s.b.altIn = !s.b.altIn;
                    s.b.sync();
                }
                d -= s.length; s = n;
            } else if (d < 0) {
                TrackSegment p = s.preceding(level());
                if (p == null) return new At(s, 0, true);
                d += p.length; s = p;
            } else break;
        }
        return new At(s, d, false);
    }

    /** Client : avance à la vitesse connue, puis rattrape 20 % de l'écart avec le serveur (mouvement fluide). */
    void follow() {
        TrackSegment server = TrackSegment.of(level(), entityData.get(SEG), entityData.get(SEG_END));
        if (server == null) return;
        double sd = entityData.get(DIST);
        TrackSegment mine = clientSeg == null ? null : TrackSegment.of(level(), clientSeg, clientEnd);
        At at = mine == null ? new At(server, sd, false) : walk(mine, clientDist + entityData.get(SPEED));
        if (mine != null && fresh) {
            double gap = Double.NaN;
            TrackSegment next = at.s().following(level()), prev = at.s().preceding(level());
            if (same(server, at.s())) gap = sd - at.d();
            else if (same(server, next)) gap = at.s().length + sd - at.d();
            else if (same(server, prev)) gap = sd - prev.length - at.d();
            at = Math.abs(gap) < 2 ? walk(at.s(), at.d() + 0.2 * gap) : new At(server, sd, false);
        }
        fresh = false;
        clientSeg = at.s().a.getBlockPos();
        clientEnd = at.s().b.getBlockPos();
        clientDist = at.d();
    }

    static boolean same(TrackSegment x, TrackSegment y) {
        return y != null && x.a.getBlockPos().equals(y.a.getBlockPos()) && x.b.getBlockPos().equals(y.b.getBlockPos());
    }

    /** Distance jusqu'à la fin de la zone de gare / dépôt où se trouve l'avant, ou -1 hors zone. */
    double holdRoom(TrackSegment s, double d) {
        if (!s.a.type.holds()) return -1;
        double room = s.length - d;
        for (int i = 0; i < 8; i++) {
            s = s.following(level());
            if (s == null || !s.a.type.holds()) break;
            room += s.length;
        }
        return Math.max(0, room);
    }

    static double approach(double speed, double step) { return Math.signum(speed) * Math.max(0, Math.abs(speed) - step); }

    void physics() {
        TrackSegment s = head();
        double last = entityData.get(SPEED), d = entityData.get(DIST);
        if (s == null) { entityData.set(SPEED, 0F); return; } // rail coupé : le train s'arrête

        double slope = 0, chain = 0;
        boolean brake = false, brakeHold = false;
        for (int i = 0; i < cars(); i++) {
            if (frames != null && i < frames.length && frames[i] != null) slope += frames[i].tangent().y;
            AnchorBlockEntity a = anchorUnder(d - i * SPACING);
            if (a == null) continue;
            if (a.chain) chain = Math.max(chain, ChainMotorBlock.chainSpeed(level(), a));
            if (a.type == TrackType.FREIN) { brake = true; brakeHold |= AnchorBlock.isPowered(level(), a.getBlockPos()); }
        }
        double room = holdRoom(s, d);
        boolean holding = room >= 0;
        if (!holding) { dispatched = false; waited = 0; }
        else dispatched |= AnchorBlock.isPowered(level(), s.a.getBlockPos());

        double speed = (last - GRAVITY * slope / cars()) * FRICTION;
        flag(CHAIN, false);
        if (stopped()) speed = approach(last, 0.03); // arrêt d'urgence : le train reste bloqué, même en pente
        else if (holding && !dispatched) {
            if (last == 0) { // à quai : départ automatique après la durée réglée sur le rail
                speed = 0;
                if (s.a.type == TrackType.STATION && !manual() && ++waited >= s.a.wait * 20) dispatched = true;
            } else if (last > 0) { // arrivée : freinage progressif jusqu'au bout de la gare
                double target = room < 0.1 ? 0 : Math.max(0.04, Math.sqrt(2 * STATION_BRAKE * room));
                speed = last > target ? Math.max(target, last - 0.08) : Math.max(last, Math.min(target, 0.04));
            } else speed = approach(last, 0.02);
        } else if (holding) speed = Math.max(last, Math.min(LAUNCH_SPEED, last + 0.008));
        else if (brakeHold) speed = approach(last, 0.02);
        else {
            if (brake && Math.abs(last) > SLOW_SPEED) speed = Math.signum(last) * Math.max(SLOW_SPEED, Math.abs(last) - BRAKE);
            if (chain > 0 && speed <= chain) { speed = chain; flag(CHAIN, true); } // la chaîne tire le train
        }
        speed = Math.max(-MAX_SPEED, Math.min(MAX_SPEED, speed));

        At at = walk(s, d + speed);
        if (at.blocked()) speed = 0;
        entityData.set(SEG, at.s().a.getBlockPos());
        entityData.set(SEG_END, at.s().b.getBlockPos());
        entityData.set(DIST, (float) at.d());
        entityData.set(SPEED, (float) speed);
    }

    /** Lance le train s'il attend en gare ou au dépôt. */
    public boolean dispatch() {
        TrackSegment s = head();
        if (dispatched || stopped() || s == null || !s.a.type.holds()) return false;
        waited = 0;
        return dispatched = true;
    }

    // --- passagers : 4 places par wagon, on s'assoit à la place visée
    int seatOf(Entity e) { CompoundTag t = entityData.get(SEATING); String k = "" + e.getId(); return t.contains(k) ? t.getInt(k) : -1; }

    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().size() < cars() * 4; }

    Vec3 seatPos(int seat) {
        TrackSegment.Frame f = frames[Math.min(frames.length - 1, seat / 4)];
        double[] o = SEATS[seat % 4];
        // assise du modèle à 9 px au-dessus du rail
        return f.pos().add(f.up().scale(0.16)).add(f.right().scale(o[0])).add(f.tangent().scale(o[1]));
    }

    @Override protected void positionRider(Entity e, MoveFunction move) {
        if (frames == null) return;
        int seat = seatOf(e);
        if (seat < 0 || seat >= frames.length * 4) seat = 0;
        Vec3 p = seatPos(seat);
        move.accept(e, p.x, p.y + e.getMyRidingOffset(), p.z);
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || frames == null || !canAddPassenger(player)) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        // place libre la plus proche du regard du joueur
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        CompoundTag taken = entityData.get(SEATING);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int seat = 0; seat < frames.length * 4; seat++) {
            final int sNum = seat;
            if (taken.getAllKeys().stream().anyMatch(k -> taken.getInt(k) == sNum)) continue;
            Vec3 to = seatPos(seat).subtract(eye);
            double along = Math.max(0, to.dot(look)), dist = to.subtract(look.scale(along)).lengthSqr();
            if (dist < bestD) { bestD = dist; best = seat; }
        }
        if (best < 0 || !player.startRiding(this)) return InteractionResult.PASS;
        CompoundTag t = taken.copy();
        t.putInt("" + player.getId(), best);
        entityData.set(SEATING, t);
        return InteractionResult.CONSUME;
    }

    @Override protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (level().isClientSide) return;
        CompoundTag t = entityData.get(SEATING).copy();
        t.remove("" + e.getId());
        entityData.set(SEATING, t);
    }

    /** Boîte de clic qui englobe tous les wagons. */
    @Override protected AABB makeBoundingBox() {
        if (frames == null || frames.length == 0) return super.makeBoundingBox();
        AABB box = null;
        for (TrackSegment.Frame f : frames) {
            AABB b = new AABB(f.pos(), f.pos()).inflate(0.8).move(f.up().scale(0.4));
            box = box == null ? b : box.minmax(b);
        }
        return box;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || !(source.getEntity() instanceof Player p)) return false;
        // un coup retire le dernier wagon (rendu au joueur) ; le train disparaît avec son dernier wagon
        String c = composition();
        if (!p.getAbilities().instabuild) spawnAtLocation(new ItemStack(c.charAt(c.length() - 1) == HEAD ? Parc.WAGON_TETE : Parc.WAGON));
        ejectPassengers();
        if (c.length() == 1) discard();
        else entityData.set(CARS, c.substring(0, c.length() - 1));
        return true;
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }
    @Override public void lerpTo(double x, double y, double z, float yr, float xr, int steps, boolean tp) {} // position calculée localement
    @Override public ItemStack getPickResult() { return new ItemStack(Parc.WAGON_TETE); }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(SEG, NbtUtils.readBlockPos(tag.getCompound("Seg")));
        BlockPos end = tag.contains("SegEnd") ? NbtUtils.readBlockPos(tag.getCompound("SegEnd"))
                : level().getBlockEntity(entityData.get(SEG)) instanceof AnchorBlockEntity a ? a.activeNext() : null; // ancienne sauvegarde
        if (end != null) entityData.set(SEG_END, end);
        entityData.set(DIST, tag.getFloat("Dist"));
        entityData.set(SPEED, tag.getFloat("Speed"));
        entityData.set(CARS, tag.getString("Cars"));
        entityData.set(FLAGS, tag.getByte("Flags"));
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Seg", NbtUtils.writeBlockPos(entityData.get(SEG)));
        tag.put("SegEnd", NbtUtils.writeBlockPos(entityData.get(SEG_END)));
        tag.putFloat("Dist", entityData.get(DIST));
        tag.putFloat("Speed", entityData.get(SPEED));
        tag.putString("Cars", composition());
        tag.putByte("Flags", entityData.get(FLAGS));
    }

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }
}
