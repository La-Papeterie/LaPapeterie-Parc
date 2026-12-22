package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.Parc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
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
    static final double BOOST_ACCEL = 0.06;
    /** Monorail d'eau : vitesse de remorquage ; enfoncement du wagon dans l'eau. */
    public static final double TOW_SPEED = 0.18, WATER_DROP = 0.28;
    /** Wagon i sur un rail d'eau (calculé avec les repères). */
    public boolean[] wet;
    TrackSegment lastLocated;
    public double drop(int i) { return wet != null && i < wet.length && wet[i] ? WATER_DROP : 0; }
    static final double GRAVITY = 0.03, FRICTION = 0.999, MAX_SPEED = 3.0;
    static final double SLOW_SPEED = 0.2, LAUNCH_SPEED = 0.25;
    static final double BRAKE = 0.015, STATION_BRAKE = 0.015;
    private static final int MANUAL = 1, ESTOP = 2, CHAIN = 4, BRAKING = 8;
    /** Barres de sécurité : 0 = ouvertes, 100 = fermées ; BAR_STEP par tick (≈ 1,2 s). */
    static final int BAR_STEP = 4;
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
    /** Plan des wagons personnalisés : clé = numéro du wagon (absent = wagon d'origine). */
    static final EntityDataAccessor<CompoundTag> DESIGNS = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.COMPOUND_TAG);
    static final EntityDataAccessor<Integer> BARS = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(CoasterTrain.class, EntityDataSerializers.BYTE);
    /** Départ donné (serveur) : le train quitte la gare. */
    boolean dispatched;
    /** Départ demandé : les barres se ferment, puis le train part. */
    boolean departing;
    int barDir;
    /** Barres au tick précédent et courant (pour l'animation du rendu). */
    public float barsPrev, barsNow;
    /** Ticks passés à l'arrêt en gare, et immobile par panne ou arrêt d'urgence. */
    int waited, idle;
    /** Position suivie par le client : il avance seul à chaque tick et se recale en douceur sur le serveur. */
    BlockPos clientSeg, clientEnd;
    double clientDist;
    boolean fresh;

    /** Repères des wagons (tick courant et précédent), pour le rendu et les passagers. */
    public TrackSegment.Frame[] frames, prevFrames;

    public CoasterTrain(EntityType<?> type, Level level) { super(type, level); noPhysics = true; setNoGravity(true); }

    public CoasterTrain(Level level, BlockPos seg, double dist, String cars, CompoundTag design) {
        this(level, seg, dist, cars);
        if (design != null) { CompoundTag t = new CompoundTag(); t.put("0", design); entityData.set(DESIGNS, t); }
    }

    public CoasterTrain(Level level, BlockPos seg, double dist, String cars) {
        this(Parc.TRAIN_TYPE, level);
        entityData.set(SEG, seg);
        home = seg;
        if (level.getBlockEntity(seg) instanceof AnchorBlockEntity a && a.activeNext() != null) entityData.set(SEG_END, a.activeNext());
        entityData.set(DIST, (float) dist);
        entityData.set(CARS, cars);
        updateFrames();
        prevFrames = frames;
        // sans ça l'entité naît en 0,0,0 : loin de là, dans un chunk non chargé, elle ne bouge jamais et le wagon semble perdu
        setPos(frames[0].pos());
    }

    public String composition() { return entityData.get(CARS).isEmpty() ? String.valueOf(HEAD) : entityData.get(CARS); }

    public int cars() { return composition().length(); }

    /** Train arrêté sur un rail de dépôt (celui-ci, ou n'importe lequel si null) : on peut y accrocher des wagons. */
    public boolean inDepot(AnchorBlockEntity depot) {
        if (Math.abs(entityData.get(SPEED)) > 0.01) return false;
        // support visé : la tête a pu avancer sur le tronçon suivant, on regarde sous chaque wagon
        for (int i = 0; i < cars(); i++) {
            AnchorBlockEntity a = anchorUnder(entityData.get(DIST) - i * SPACING);
            if (a != null && a.type.isDepot() && (depot == null || a.depotStart() == depot.depotStart())) return true;
        }
        return false;
    }

    /** Accroche un wagon à l'arrière : le train avance d'une longueur de wagon pour lui faire de la place. */
    public CompoundTag design(int car) { CompoundTag t = entityData.get(DESIGNS); return t.contains("" + car, 10) ? t.getCompound("" + car) : null; }

    public boolean addCar(char code) { return addCar(code, null); }

    public boolean addCar(char code, CompoundTag design) {
        if (cars() >= MAX_CARS) return false;
        if (design != null) { CompoundTag t = entityData.get(DESIGNS).copy(); t.put("" + cars(), design); entityData.set(DESIGNS, t); }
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
        entityData.define(BARS, 0);
        entityData.define(CARS, String.valueOf(HEAD));
        entityData.define(SEATING, new CompoundTag());
        entityData.define(DESIGNS, new CompoundTag());
    }

    @Override public void tick() {
        super.tick();
        barsPrev = barsNow;
        barsNow = entityData.get(BARS);
        if (level().isClientSide) follow();
        else physics();
        prevFrames = frames;
        updateFrames();
        if (prevFrames == null || prevFrames.length != frames.length) prevFrames = frames;
        if (frames.length > 0 && frames[0] != null) {
            // train fantôme de la 1.1.0, resté en 0,0,0 : il ne rejoint son dépôt que si la place est libre
            if (!level().isClientSide && tickCount <= 2 && position().distanceTo(frames[0].pos()) > 64
                    && !level().getEntitiesOfClass(CoasterTrain.class, new AABB(frames[0].pos(), frames[0].pos()).inflate(12), t -> t != this).isEmpty()) { discard(); return; }
            setPos(frames[0].pos());
        }
        if (level().isClientSide) { splash(); noises(); }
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
        lastLocated = s;
        return s == null ? null : s.at(d);
    }

    void updateFrames() {
        int n = cars();
        TrackSegment.Frame[] f = new TrackSegment.Frame[n];
        boolean[] wt = new boolean[n];
        double d = dist();
        for (int i = 0; i < n; i++) {
            f[i] = locate(d - i * SPACING);
            wt[i] = lastLocated != null && lastLocated.a.type.water();
            if (f[i] == null) f[i] = i > 0 && f[i - 1] != null ? f[i - 1] : new TrackSegment.Frame(position(), new Vec3(0, 0, 1), new Vec3(0, 1, 0));
        }
        frames = f;
        wet = wt;
    }

    /** Chemin parcouru (client), pour rythmer les bruits, et état au tick précédent. */
    private double odometer;
    private boolean wasBraking, wasSteep;

    /** Bruits brefs, au rythme du chemin parcouru : cliquet de la chaîne, joints de rail sous chaque wagon, purge des freins, arrivée dans l'eau. */
    private void noises() {
        double speed = Math.abs(entityData.get(SPEED)), before = odometer;
        odometer += speed;
        if (onChain() && Math.floor(odometer / 0.45) != Math.floor(before / 0.45)) play(Parc.SND_CHAIN, frames.length - 1, 0.8F, 0.95F + random.nextFloat() * 0.1F);
        else if (speed > 0.12 && !wet[0]) for (int i = 0; i < frames.length; i++) // un joint tous les 8 blocs
            if (Math.floor((odometer - i * SPACING) / 8) != Math.floor((before - i * SPACING) / 8)) play(Parc.SND_JOINT, i, (float) Math.min(1, 0.25 + speed * 0.4), 0.9F + (float) Math.min(0.5, speed * 0.2));
        if (braking() && !wasBraking) play(Parc.SND_BRAKE, 0, 1, 0.9F + random.nextFloat() * 0.2F);
        wasBraking = braking();
        double fall = -frames[0].tangent().y * Math.signum(entityData.get(SPEED));
        if (wet[0] && wasSteep && fall < 0.25 && speed > 0.3) { // bas de la glissière : gerbe d'eau
            play(Parc.SND_SPLASH, 0, (float) Math.min(1, speed), 0.9F + random.nextFloat() * 0.2F);
            TrackSegment.Frame f = frames[0];
            for (int k = 0; k < 60; k++) {
                Vec3 p = f.pos().add(f.tangent().scale(1 + random.nextDouble())).add(f.right().scale((random.nextDouble() - 0.5) * 1.6));
                Vec3 v = f.right().scale((random.nextDouble() - 0.5) * 0.5).add(f.tangent().scale(speed * 0.4));
                level().addParticle(ParticleTypes.SPLASH, p.x, p.y + 0.2, p.z, v.x, 0.3 + random.nextDouble() * 0.4, v.z);
            }
        }
        wasSteep = fall > 0.25 || wasSteep && fall > 0.1;
    }

    private void play(net.minecraft.sounds.SoundEvent s, int car, float volume, float pitch) {
        Vec3 p = frames[car].pos();
        level().playLocalSound(p.x, p.y, p.z, s, SoundSource.NEUTRAL, volume, pitch, false);
    }

    /** Éclaboussures autour des wagons qui flottent. */
    void splash() {
        if (wet == null || Math.abs(entityData.get(SPEED)) < 0.08 || random.nextInt(3) != 0) return;
        for (int i = 0; i < frames.length; i++) {
            if (!wet[i] || frames[i] == null) continue;
            TrackSegment.Frame f = frames[i];
            Vec3 p = f.pos().subtract(f.up().scale(0.12)).add(f.right().scale((random.nextDouble() - 0.5) * 1.3)).add(f.tangent().scale(random.nextDouble() * 1.4 - 0.7));
            level().addParticle(ParticleTypes.SPLASH, p.x, p.y, p.z, 0, 0.06, 0);
        }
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
    public boolean braking() { return flag(BRAKING); }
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
        if (s == null) { entityData.set(SPEED, 0F); moveBars(-BAR_STEP); return; } // rail coupé : le train s'arrête et libère ses passagers

        double slope = 0, chain = 0, boost = 0, tow = 0;
        boolean brake = false, brakeHold = false, dry = false;
        for (int i = 0; i < cars(); i++) {
            if (frames != null && i < frames.length && frames[i] != null) slope += frames[i].tangent().y;
            AnchorBlockEntity a = anchorUnder(d - i * SPACING);
            if (a == null) continue;
            if (a.chain) {
                double cs = ChainMotorBlock.chainSpeed(level(), a);
                if (a.boost) boost = Math.max(boost, cs * 5); else chain = Math.max(chain, cs);
            }
            if (a.type == TrackType.EAU) tow = TOW_SPEED;
            if (a.type == TrackType.GLISSE && !Flume.fed(level(), a)) dry = true; // sans eau, la glissière freine
            if (a.type == TrackType.FREIN) { brake = true; brakeHold |= AnchorBlock.isPowered(level(), a.getBlockPos()); }
        }
        double room = holdRoom(s, d);
        boolean holding = room >= 0;
        if (!holding) { dispatched = departing = false; waited = 0; }
        else departing |= AnchorBlock.isPowered(level(), s.a.getBlockPos());

        double speed = (last - GRAVITY * slope / cars()) * FRICTION;
        flag(CHAIN, false);
        if (stopped()) speed = approach(last, 0.03); // arrêt d'urgence : le train reste bloqué, même en pente
        else if (holding && !dispatched) {
            if (last == 0) { // à quai : départ automatique après la durée réglée sur le rail
                speed = 0;
                // les barres se ferment pendant les dernières ticks de l'attente, puis le train part
                if (!departing && s.a.type.isStation() && !manual() && ++waited >= s.a.wait * 20 - 100 / BAR_STEP) departing = true;
                if (departing) { if (moveBars(BAR_STEP) == 100) dispatched = true; } else moveBars(-BAR_STEP);
            } else if (last > 0) { // arrivée : freinage progressif jusqu'au bout de la gare
                double target = room < 0.1 ? 0 : Math.max(0.04, Math.sqrt(2 * STATION_BRAKE * room));
                speed = last > target ? Math.max(target, last - 0.08) : Math.max(last, Math.min(target, 0.04));
            } else speed = approach(last, 0.02);
        } else if (holding) speed = Math.max(last, Math.min(LAUNCH_SPEED, last + 0.008));
        else if (brakeHold) speed = approach(last, 0.02);
        else {
            if (brake && Math.abs(last) > SLOW_SPEED) speed = Math.signum(last) * Math.max(SLOW_SPEED, Math.abs(last) - BRAKE);
            if (tow > 0 && speed <= tow) speed = tow; // le monorail tire le bateau
            if (dry && Math.abs(speed) > 0.02) speed *= 0.93;
            if (chain > 0 && speed <= chain) { speed = chain; flag(CHAIN, true); } // la chaîne tire le train
            if (boost > 0 && speed > 0.02 && speed < boost) speed = Math.min(boost, speed + BOOST_ACCEL); // le booster pousse jusqu'à sa vitesse
        }
        speed = Math.max(-MAX_SPEED, Math.min(MAX_SPEED, speed));
        // immobile 10 s (panne hors d'une gare, arrêt d'urgence n'importe où) : évacuation, sinon les passagers seraient enfermés
        idle = holding && !stopped() || Math.abs(speed) > 0.02 ? 0 : idle + 1;
        if (idle > 200) moveBars(-BAR_STEP); else if (!holding) moveBars(BAR_STEP);
        flag(BRAKING, speed < last - 0.004 && (brake || brakeHold || holding));

        At at = walk(s, d + speed);
        if (at.blocked()) speed = 0;
        entityData.set(SEG, at.s().a.getBlockPos());
        entityData.set(SEG_END, at.s().b.getBlockPos());
        entityData.set(DIST, (float) at.d());
        entityData.set(SPEED, (float) speed);
    }

    /** Dépôt d'où le train est parti (pour le rappel). */
    BlockPos home;

    /** Dépôt le plus proche sur la voie : on remonte le circuit à reculons, puis vers l'avant (train bloqué n'importe où, ancienne sauvegarde). */
    BlockPos findDepot() {
        AnchorBlockEntity start = level().getBlockEntity(entityData.get(SEG)) instanceof AnchorBlockEntity a ? a : null;
        for (boolean back : new boolean[] { true, false }) {
            AnchorBlockEntity a = start;
            for (int i = 0; i < 4096 && a != null; i++) {
                if (a.type.isDepot() && a.activeNext() != null) return a.getBlockPos();
                BlockPos n = back ? a.activePrev() : a.activeNext();
                a = n != null && level().getBlockEntity(n) instanceof AnchorBlockEntity x && x != start ? x : null;
            }
        }
        return null;
    }

    /** Ramène le train au dépôt, à l'arrêt, barres ouvertes. */
    public boolean recall() {
        if (home == null || !(level().getBlockEntity(home) instanceof AnchorBlockEntity ok && ok.type.isDepot() && ok.activeNext() != null)) home = findDepot();
        if (home == null || !(level().getBlockEntity(home) instanceof AnchorBlockEntity a) || a.activeNext() == null) return false;
        entityData.set(SEG, home);
        entityData.set(SEG_END, a.activeNext());
        entityData.set(DIST, (float) (SPACING / 2 + (cars() - 1) * SPACING));
        entityData.set(SPEED, 0F);
        entityData.set(BARS, 0);
        dispatched = departing = false;
        waited = 0;
        return true;
    }

    /** Lance le train s'il attend en gare ou au dépôt. */
    public boolean dispatch() {
        TrackSegment s = head();
        if (departing || dispatched || stopped() || s == null || !s.a.type.holds()) return false;
        return departing = true;
    }

    /** Ferme (delta > 0) ou ouvre les barres ; joue le bruit du vérin au début du mouvement. */
    int moveBars(int delta) {
        int old = entityData.get(BARS), now = Math.max(0, Math.min(100, old + delta));
        if (now == old) { barDir = 0; return now; }
        entityData.set(BARS, now);
        if (barDir != Integer.signum(delta)) {
            barDir = Integer.signum(delta);
            level().playSound(null, getX(), getY(), getZ(), Parc.SND_BARS, SoundSource.NEUTRAL, 1F, delta > 0 ? 1F : 0.9F);
        }
        return now;
    }

    // --- passagers : 4 places par wagon, on s'assoit à la place visée
    int seatOf(Entity e) { CompoundTag t = entityData.get(SEATING); String k = "" + e.getId(); return t.contains(k) ? t.getInt(k) : -1; }

    /** Barrière de ce wagon fermée, même en partie : on n'y monte pas et on n'en descend pas. Un wagon sans barrière reste libre. */
    boolean locked(int car) {
        CompoundTag d = design(car);
        return entityData.get(BARS) > 0 && (d == null || d.getInt("Bar") < 2);
    }

    /** Ce passager est-il retenu par sa barrière ? */
    public boolean holdsPassenger(Entity e) { return locked(Math.max(0, Math.min(cars() - 1, seatOf(e) / 4))); }

    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().size() < cars() * 4; }

    Vec3 seatPos(int seat) {
        TrackSegment.Frame f = frames[Math.min(frames.length - 1, seat / 4)];
        double[] o = SEATS[seat % 4];
        // assise du modèle à 9 px au-dessus du rail
        return f.pos().add(f.up().scale(0.16 - drop(Math.min(frames.length - 1, seat / 4)))).add(f.right().scale(o[0])).add(f.tangent().scale(o[1]));
    }

    /** Point de vue d'un passager : œil dans le repère du wagon (suit les loopings) et orientation du wagon. */
    public record View(Vec3 eye, org.joml.Quaternionf quat) {}

    public View view(Entity e, float pt) {
        if (frames == null || frames.length == 0) return null;
        int seat = seatOf(e);
        if (seat < 0 || seat >= frames.length * 4) seat = 0;
        int i = Math.min(frames.length - 1, seat / 4);
        TrackSegment.Frame b = frames[i], a = prevFrames != null && i < prevFrames.length && prevFrames[i] != null ? prevFrames[i] : b;
        Vec3 t = a.tangent().lerp(b.tangent(), pt).normalize(), up = a.up().lerp(b.up(), pt).normalize();
        Vec3 right = t.cross(up).normalize();
        up = right.cross(t);
        double[] o = SEATS[seat % 4];
        // assise 0,16 au-dessus du rail ; l'œil est 1,27 plus haut (taille du joueur assis comme le serveur le place)
        Vec3 eye = a.pos().lerp(b.pos(), pt).add(up.scale(0.16 + 1.27 - drop(i))).add(right.scale(o[0])).add(t.scale(o[1]));
        var m = new org.joml.Matrix3f((float) -right.x, (float) -right.y, (float) -right.z, (float) up.x, (float) up.y, (float) up.z, (float) t.x, (float) t.y, (float) t.z);
        return new View(eye, new org.joml.Quaternionf().setFromNormalized(m));
    }

    @Override protected void positionRider(Entity e, MoveFunction move) {
        if (frames == null) return;
        int seat = seatOf(e);
        if (seat < 0 || seat >= frames.length * 4) seat = 0;
        Vec3 p = seatPos(seat);
        move.accept(e, p.x, p.y + e.getMyRidingOffset(), p.z);
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        // le train posé cache le support : un wagon en main s'accroche au lieu de faire monter le joueur
        if (player.getItemInHand(hand).getItem() instanceof WagonItem)
            return level().isClientSide ? InteractionResult.SUCCESS : WagonItem.attach(this, player, player.getItemInHand(hand));
        if (player.isSecondaryUseActive() || frames == null || !canAddPassenger(player)) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        // place libre la plus proche du regard du joueur
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        CompoundTag taken = entityData.get(SEATING);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int seat = 0; seat < frames.length * 4; seat++) {
            if (locked(seat / 4)) continue;
            final int sNum = seat;
            if (taken.getAllKeys().stream().anyMatch(k -> taken.getInt(k) == sNum)) continue;
            Vec3 to = seatPos(seat).subtract(eye);
            double along = Math.max(0, to.dot(look)), dist = to.subtract(look.scale(along)).lengthSqr();
            if (dist < bestD) { bestD = dist; best = seat; }
        }
        if (best < 0 && entityData.get(BARS) > 0) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("entity.lapapeterie_parc.train_coaster.barrieres"), true);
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
        CompoundTag design = design(c.length() - 1);
        if (design != null) {
            CompoundTag t = entityData.get(DESIGNS).copy();
            t.remove("" + (c.length() - 1));
            entityData.set(DESIGNS, t);
        }
        if (!p.getAbilities().instabuild) {
            boolean head = c.charAt(c.length() - 1) == HEAD;
            ItemStack drop = new ItemStack(design != null ? (head ? Parc.WAGON_PERSO_TETE : Parc.WAGON_PERSO) : head ? Parc.WAGON_TETE : Parc.WAGON);
            if (design != null) drop.getOrCreateTag().put("Design", design);
            spawnAtLocation(drop);
        }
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
        entityData.set(BARS, tag.getInt("Bars"));
        entityData.set(DESIGNS, tag.getCompound("Designs"));
        if (tag.contains("Home")) home = NbtUtils.readBlockPos(tag.getCompound("Home"));
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Seg", NbtUtils.writeBlockPos(entityData.get(SEG)));
        tag.put("SegEnd", NbtUtils.writeBlockPos(entityData.get(SEG_END)));
        tag.putFloat("Dist", entityData.get(DIST));
        tag.putFloat("Speed", entityData.get(SPEED));
        tag.putString("Cars", composition());
        tag.putByte("Flags", entityData.get(FLAGS));
        tag.putInt("Bars", entityData.get(BARS));
        tag.put("Designs", entityData.get(DESIGNS));
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
    }

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }
}
