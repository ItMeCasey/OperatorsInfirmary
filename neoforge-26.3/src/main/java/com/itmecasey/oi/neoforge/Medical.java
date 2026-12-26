package com.itmecasey.oi.neoforge;

import com.itmecasey.barelycore.api.entity.BarelyCoreEntities;
import com.itmecasey.oi.health.Health;
import com.itmecasey.oi.health.Injuries;
import com.itmecasey.oi.health.ItemSpec;
import com.itmecasey.oi.health.Part;
import com.itmecasey.oi.health.Tuning;
import com.itmecasey.oi.script.ScriptEvents;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.common.NeoForge; // core-bypass: Core has no damage or heal hooks
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent; // core-bypass: Core has no damage hook
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent; // core-bypass: Core has no eating hook
import net.neoforged.neoforge.event.entity.living.LivingHealEvent; // core-bypass: Core has no heal hook

/** The server's side of bodies: keeps them, hurts them, and lets time pass. */
public final class Medical {
    private static final TagKey<EntityType<?>> HAS_LIMBS = TagKey.create(Registries.ENTITY_TYPE, Ids.id("has_limbs"));
    private static BarelyCoreEntities.Data<Map<String, Double>> data;
    private static final Map<LivingEntity, Health> LIVE = new WeakHashMap<>();
    private static final List<LivingEntity> ENEMIES = new ArrayList<>();
    private static final List<LivingEntity> ENEMIES_SCRATCH = new ArrayList<>();
    /** Set while the mod's own bleeding or hunger hurts, so that it is not placed on the body a second time. */
    private static boolean own;

    private Medical() {
    }

    static void register() {
        Codec<Map<String, Double>> codec = Codec.unboundedMap(Codec.STRING, Codec.DOUBLE);
        data = BarelyCoreEntities.data("oi", "health", codec, ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.DOUBLE).map(m -> (Map<String, Double>) m, HashMap::new).cast());
        BarelyCoreEntities.onJoin(entity -> {
            if (entity instanceof LivingEntity living && !(living instanceof Player) && BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(living.getType()).is(HAS_LIMBS)) {
                ENEMIES.add(living);
            }
        });
        // core-bypass: Core has no damage hook
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Pre.class, Medical::hurt);
        // core-bypass: Core has no heal hook
        NeoForge.EVENT_BUS.addListener(LivingHealEvent.class, Medical::healed);
        // core-bypass: Core has no eating hook
        NeoForge.EVENT_BUS.addListener(LivingEntityUseItemEvent.Finish.class, Medical::ate);
    }

    static void clear() {
        LIVE.clear();
        ENEMIES.clear();
        ENEMIES_SCRATCH.clear();
    }

    /** The body of anything; on the client, what the server last sent. */
    public static Health health(LivingEntity entity) {
        if (!entity.level().isClientSide()) {
            Health health = LIVE.get(entity);
            if (health != null) {
                return health;
            }
        }
        Map<String, Double> saved = data.get(entity);
        Health health = saved == null ? new Health() : new Health(saved);
        if (!entity.level().isClientSide()) {
            LIVE.put(entity, health);
        }
        return health;
    }

    public static void send(LivingEntity entity) {
        Map<String, Double> now = health(entity).save();
        if (!now.equals(data.get(entity))) {
            data.set(entity, now);
        }
    }

    /** Whether this body is hurt, hungry and treated at all. */
    public static boolean counts(LivingEntity entity) {
        if (entity instanceof Player player) {
            return !player.hasInfiniteMaterials() && !player.isSpectator() && entity.level().getDifficulty() != Difficulty.PEACEFUL;
        }
        return OiConfig.mobs.get() && BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(entity.getType()).is(HAS_LIMBS);
    }

    private static boolean limbs(LivingEntity entity) {
        return OiConfig.limbs.get() && counts(entity);
    }

    // ---- damage ----

    private static void hurt(LivingDamageEvent.Pre event) {
        LivingEntity entity = event.getEntity();
        DamageSource source = event.getSource();
        if (own || !(entity.level() instanceof ServerLevel) || !counts(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float damage = event.getNewDamage();
        float absorbed = Math.min(entity.getAbsorptionAmount(), damage);
        double real = damage - absorbed;
        if (real <= 0) {
            return;
        }
        Health health = health(entity);
        Map<String, Double> before = health.save();
        double max = entity.getMaxHealth();
        boolean limbs = OiConfig.limbs.get();
        Part part = null;
        Injuries.Cause cause = null;
        Entity direct = source.getDirectEntity();
        java.util.function.DoubleSupplier random = () -> entity.getRandom().nextDouble();
        ArmoryLink.Hit bullet = Tuning.armoryHitZones.getAsBoolean() ? ArmoryLink.current(entity) : null;
        if (bullet != null) {
            part = switch (bullet.part()) {
                case "head" -> Part.HEAD;
                case "stomach" -> Part.STOMACH;
                case "arms" -> random.getAsDouble() < .5 ? Part.LEFT_ARM : Part.RIGHT_ARM;
                case "legs" -> random.getAsDouble() < .5 ? Part.LEFT_LEG : Part.RIGHT_LEG;
                default -> Part.CHEST;
            };
            // a plate that stops a bullet leaves a bruise, not a wound
            cause = bullet.through() ? Injuries.Cause.HIT : null;
            if (limbs) {
                health.damage(part, real, max);
            }
        } else if (source.is(DamageTypeTags.IS_FALL)) {
            cause = Injuries.Cause.FALL;
            part = random.getAsDouble() < .5 ? Part.LEFT_LEG : Part.RIGHT_LEG;
            if (limbs) {
                health.damage(Part.LEFT_LEG, real / 2, max);
                health.damage(Part.RIGHT_LEG, real / 2, max);
            }
        } else if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            cause = Injuries.Cause.EXPLOSION;
            part = Part.values()[entity.getRandom().nextInt(Part.values().length)];
            if (limbs) {
                health.spread(real, max);
            }
        } else if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.SONIC_BOOM) || source.is(DamageTypes.THORNS)) {
            if (limbs) {
                health.spread(real, max);
            }
        } else if (direct instanceof Projectile) {
            cause = Injuries.Cause.HIT;
            part = Injuries.byHeight((direct.getY() - entity.getY()) / entity.getBbHeight(), random);
            if (limbs) {
                health.damage(part, real, max);
            }
        } else if (direct instanceof LivingEntity attacker) {
            cause = Injuries.Cause.HIT;
            part = Injuries.melee(attacker.getBbHeight() < 1, random);
            if (limbs) {
                health.damage(part, real, max);
            }
        } else if (limbs) {
            health.spread(real, max);
        }
        if (cause != null && OiConfig.injuries.get()) {
            Injuries.roll(health, cause, part, real, OiConfig.chance.get(), random);
        }
        announce(entity, health, before);
        if (entity instanceof ServerPlayer player) {
            PainSounds.hit(player, real);
        }
        if (limbs) {
            // the game's health follows the head and chest
            float loss = health.dead() ? entity.getHealth() + 1000 : (float) Math.max(0, entity.getHealth() - health.vital() * max);
            event.setNewDamage(absorbed + loss);
        }
        send(entity);
    }

    /** Sends Armory what the body does to stamina and aim, for a little longer than until the next time. */
    private static void steady(ServerPlayer player, Health health) {
        Health.Aim aim = health.aim(Specs::get);
        if (!aim.none()) {
            ArmoryLink.affect(player, (float) aim.legs(), (float) aim.arms(), (float) aim.back(), (float) aim.sway(), 25);
        }
    }

    /** Tells scripts what a hit did; a listener that cancels takes it back. */
    private static void announce(LivingEntity entity, Health health, Map<String, Double> before) {
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }
        String name = player.getGameProfile().name();
        for (Part part : Part.values()) {
            for (String key : new String[] {"bleed.", "broken."}) {
                String full = key + part.key();
                double old = before.getOrDefault(full, 0.0);
                if (health.get(full) > old) {
                    String injury = key.equals("broken.") ? "fracture" : health.get(full) == Health.HEAVY ? "heavy_bleeding" : "light_bleeding";
                    if (!ScriptEvents.fire("injured", "player", name, "part", part.key(), "injury", injury)) {
                        health.set(full, old);
                    }
                }
            }
            String lost = "lost." + part.key();
            if (health.destroyed(part) && before.getOrDefault(lost, 0.0) < 1 && !ScriptEvents.fire("partDestroyed", "player", name, "part", part.key())) {
                health.set(lost, 1 - 1 / (player.getMaxHealth() * part.share()));
            }
        }
    }

    /** A change from a script or a command. */
    public static void change(ServerPlayer player, BiConsumer<Health, Double> what) {
        Health health = health(player);
        what.accept(health, (double) player.getMaxHealth());
        follow(player, health);
    }

    /** Brings the game's health in line after the body was changed by hand, killing properly if it has to. */
    private static void follow(ServerPlayer player, Health health) {
        send(player);
        if (limbs(player)) {
            if (health.dead()) {
                kill(player);
            } else {
                player.setHealth((float) (health.vital() * player.getMaxHealth()));
            }
        }
    }

    private static void follow(Player player, Health health) {
        if (player instanceof ServerPlayer server) {
            follow(server, health);
        }
    }

    private static void kill(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel level) {
            own = true;
            entity.hurtServer(level, level.damageSources().generic(), Float.MAX_VALUE);
            own = false;
        }
    }

    public static void reset(ServerPlayer player) {
        Health health = health(player);
        health.save().keySet().forEach(key -> health.set(key, 0));
        player.setHealth(player.getMaxHealth());
        send(player);
    }

    private static void healed(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || !limbs(entity)) {
            return;
        }
        Health health = health(entity);
        health.heal(event.getAmount(), entity.getMaxHealth());
        event.setAmount((float) Math.max(0, health.vital() * entity.getMaxHealth() - entity.getHealth()));
        send(entity);
    }

    // ---- items ----

    /** Whether medicine that heals has anything to do. */
    static boolean healable(Player player) {
        return OiConfig.limbs.get() ? health(player).healable() : player.getHealth() < player.getMaxHealth();
    }

    static void take(Player player, String name) {
        take(player, name, null);
    }

    static void take(Player player, String name, Part at) {
        ItemSpec spec = Specs.get(name);
        Health health = health(player);
        if (spec.food()) {
            int nutrition = (int) spec.get("nutrition");
            if (nutrition > 0) {
                player.getFoodData().eat(new FoodProperties(nutrition, (float) spec.get("saturation"), true));
            }
        }
        int injuries = health.injuries();
        health.use(name, player instanceof ServerPlayer server ? spec.stronger(skill(server, TheaterLink.PHARMACY)) : spec,
                player.getMaxHealth(), at);
        if (player instanceof ServerPlayer server && !spec.food() && Tuning.statistics.getAsBoolean()) {
            TheaterLink.stat(server, "medicine.used", 1);
            TheaterLink.stat(server, "injuries.treated", injuries - health.injuries());
        }
        // without Armory there is no sway to steady, so steady arms are the game's own haste
        if (spec.get("arms_use") > 0 && !ArmoryLink.active()) {
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, (int) spec.get("lasts")));
        }
        spec.clears().forEach(id -> effect(id).ifPresent(player::removeEffect));
        follow(player, health);
        ScriptEvents.fire("itemUsed", "player", player.getGameProfile().name(), "item", "oi:" + name);
    }

    private static java.util.Optional<net.minecraft.core.Holder.Reference<MobEffect>> effect(String id) {
        return BuiltInRegistries.MOB_EFFECT.get(net.minecraft.resources.Identifier.parse(id));
    }

    private static void ate(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && !(event.getItem().getItem() instanceof OiItem) && OiConfig.needs.get() && counts(player)) {
            double[] gain = OtherFood.of(event.getItem());
            if (gain != null) {
                Health health = health(player);
                health.energy(gain[0] * Tuning.otherFoodEnergy.getAsDouble());
                health.hydration(gain[1] * Tuning.otherFoodHydration.getAsDouble());
                send(player);
            }
        }
    }

    private static double skill(ServerPlayer player, String effect) {
        return Tuning.skills.getAsBoolean() ? TheaterLink.bonus(player, effect) : 0;
    }

    // ---- time ----

    static void tick(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(Medical::tick);
        ENEMIES.removeIf(entity -> entity.isRemoved() || !entity.isAlive());
        ENEMIES_SCRATCH.clear();
        ENEMIES_SCRATCH.addAll(ENEMIES);
        try {
            for (int i = 0, n = ENEMIES_SCRATCH.size(); i < n; i++) {
                tick(ENEMIES_SCRATCH.get(i));
            }
        } finally {
            ENEMIES_SCRATCH.clear();
        }
    }

    private static void tick(LivingEntity entity) {
        if (!entity.isAlive()) {
            return;
        }
        if (!counts(entity)) {
            condition(entity, null);
            return;
        }
        Health health = health(entity);
        double max = entity.getMaxHealth();
        boolean limbs = OiConfig.limbs.get();
        boolean player = entity instanceof Player;
        if (limbs) {
            // alive with no head or chest: a totem or another mod prevented the death
            health.revive(max);
            // whatever changed the health without saying so
            double expected = health.vital() * max;
            if (entity.getHealth() > expected + .01) {
                health.heal(entity.getHealth() - expected, max);
                entity.setHealth((float) (health.vital() * max));
            } else if (entity.getHealth() < expected - .01) {
                health.spread(expected - entity.getHealth(), max);
                entity.setHealth((float) (health.vital() * max));
            }
        }
        boolean needs = player && OiConfig.needs.get();
        // without limbs healing items fill the hearts
        if (!limbs && health.get("heal_ticks") > 0) {
            entity.heal((float) health.get("heal_rate"));
        }
        Health.Toll toll = health.tick(Specs::get, max, entity.isSprinting(), needs, OiConfig.drain.get());
        if (player) {
            regenerate((Player) entity, health, max);
            keepImmune(entity, health);
        }
        double harm = toll.spread() + toll.parts().values().stream().mapToDouble(d -> d).sum();
        if (limbs) {
            toll.parts().forEach((part, amount) -> health.damage(part, amount, max));
            if (toll.spread() > 0) {
                health.spread(toll.spread(), max);
            }
        }
        if (harm > 0 && entity.level() instanceof ServerLevel level) {
            float loss = limbs ? (float) Math.max(0, entity.getHealth() - health.vital() * max) : (float) harm;
            if (health.dead() || loss >= entity.getHealth()) {
                kill(entity);
            } else if (loss > 0) {
                entity.setHealth(entity.getHealth() - loss);
            }
        }
        // the game's health follows what this tick healed or hurt, so that the next one does not read it as someone else's doing
        if (limbs && entity.isAlive() && !health.dead()) {
            entity.setHealth((float) (health.vital() * max));
        }
        condition(entity, health);
        if (entity instanceof ServerPlayer server) {
            PainSounds.tick(server, health);
        }
        if (entity instanceof ServerPlayer server && entity.tickCount % 20 == 0) {
            health.treatmentSkill(skill(server, TheaterLink.SURGERY));
        }
        if (entity instanceof ServerPlayer server && entity.tickCount % 10 == 0 && ArmoryLink.active() && Tuning.armoryStamina.getAsBoolean()) {
            steady(server, health);
        } else if (entity instanceof Mob mob && entity.tickCount % 10 == 0 && ArmoryLink.active() && health.armsBad()) {
            ArmoryLink.affect(mob, (float) Tuning.hurtEnemySway.getAsDouble(), (float) Tuning.hurtEnemyShake.getAsDouble(), 25);
        }
        if (entity.tickCount % 10 == 0 || harm > 0) {
            send(entity);
        }
    }

    /** Limbs heal at the game's own pace even when head and chest are whole, where the game itself would not heal. */
    private static void regenerate(Player player, Health health, double max) {
        if (!OiConfig.limbs.get() || player.getHealth() < max || health.unhurt()) {
            return;
        }
        MobEffectInstance effect = player.getEffect(MobEffects.REGENERATION);
        double amount = Tuning.naturalHealAmount.getAsDouble();
        if (Tuning.regenerationHealsLimbs.getAsBoolean() && effect != null && player.tickCount % Math.max(1, 50 >> effect.getAmplifier()) == 0) {
            health.heal(amount, max);
        }
        int every = (int) Math.max(1, Math.round(Tuning.naturalHealIntervalSeconds.getAsDouble() * 20));
        if (Tuning.naturalHealing.getAsBoolean() && player.tickCount % every == 0
                && player.getFoodData().getFoodLevel() >= Tuning.naturalHealFoodLevel.getAsDouble()
                && ((ServerLevel) player.level()).getGameRules().get(GameRules.NATURAL_HEALTH_REGENERATION)) {
            health.heal(amount, max);
            player.causeFoodExhaustion((float) Tuning.naturalHealExhaustion.getAsDouble());
        }
    }

    private static void keepImmune(LivingEntity entity, Health health) {
        for (String name : Specs.names()) {
            if (health.get("on." + name) > 0) {
                ItemSpec spec = Specs.get(name);
                spec.immune().forEach(id -> effect(id).ifPresent(entity::removeEffect));
            }
        }
    }

    // ---- what injuries do to movement ----

    private static void condition(LivingEntity entity, Health health) {
        double speed = 0;
        double arms = 0;
        if (health != null) {
            if (health.legsBad()) {
                speed -= Tuning.brokenLegSlow.getAsDouble();
                if (entity.isSprinting() && Tuning.brokenLegStopsSprint.getAsBoolean()) {
                    entity.setSprinting(false);
                }
            } else if (health.get("splinted") > 0) {
                speed -= Tuning.splintedSlow.getAsDouble();
            }
            for (String name : Specs.names()) {
                if (health.get("on." + name) > 0 && Specs.get(name).get("speed") > 0) {
                    speed += Specs.get(name).get("speed") - 1;
                }
            }
            arms = 1 / health.useFactor() - 1;
        }
        modify(entity, Attributes.MOVEMENT_SPEED, speed);
        modify(entity, Attributes.ATTACK_SPEED, arms);
        modify(entity, Attributes.BLOCK_BREAK_SPEED, arms);
    }

    private static void modify(LivingEntity entity, net.minecraft.core.Holder<Attribute> attribute, double factor) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (factor == 0) {
            instance.removeModifier(Ids.id("injury"));
        } else {
            AttributeModifier old = instance.getModifier(Ids.id("injury"));
            if (old == null || old.amount() != factor) {
                instance.addOrUpdateTransientModifier(new AttributeModifier(Ids.id("injury"), factor, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    static void respawn(ServerPlayer player) {
        LIVE.remove(player);
    }

}
