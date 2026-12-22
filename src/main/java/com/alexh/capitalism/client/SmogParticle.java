package com.alexh.capitalism.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

// The Cooling Vent's smog (decor/CoolingVentBlock, Decorations.md > Cooling Vent): a huge, dirty brown-grey puff (vanilla's
// big smoke sprites, tinted) that shoots up out of the vent, slows about 15-20 blocks up, and hangs there for half a
// minute, spreading and drifting with the wind into a smog cloud over the whole block. It grows from about 3 blocks
// across to about 9. Its type ignores the particle distance limit (core/ModParticles.SMOG), so the cloud shows from
// across town, not just within 32 blocks. Kept to MAX_LIVE puffs at once, so a roof of forty vents stays playable.
public class SmogParticle extends SingleQuadParticle {

    public static final int MAX_LIVE = 2500;
    private static int live;

    // The wind: every WIND_SPELL ticks (3 minutes) it picks a new direction and strength, and turns smoothly toward it
    // over the whole spell, so the smog cloud slowly swings round. Worked out from the world's game time (the same
    // spells on every player's screen, so everyone sees it drift the same way).
    private static final long WIND_SPELL = 3 * 60 * 20;
    private static final double WIND_MIN = 0.012, WIND_MAX = 0.03;

    // this spell's wind direction (radians) and strength, from its number
    private static double spellAngle(long spell) {
        return new java.util.Random(spell * 0x9E3779B97F4A7C15L + 0x5106L).nextDouble() * Math.PI * 2;
    }

    private static double spellStrength(long spell) {
        return WIND_MIN + new java.util.Random(spell * 0xC2B2AE3D27D4EB4FL + 0x5106L).nextDouble() * (WIND_MAX - WIND_MIN);
    }

    // the wind now: {x, z}, eased from the last spell's wind to this one's (always turning the short way round)
    static double[] wind(long gameTime) {
        long spell = Math.floorDiv(gameTime, WIND_SPELL);
        double t = (gameTime - spell * WIND_SPELL) / (double) WIND_SPELL;
        t = t * t * (3 - 2 * t);
        double from = spellAngle(spell - 1), to = spellAngle(spell);
        double turn = Mth.wrapDegrees(Math.toDegrees(to - from));
        double angle = from + Math.toRadians(turn) * t;
        double strength = Mth.lerp(t, spellStrength(spell - 1), spellStrength(spell));
        return new double[]{Math.cos(angle) * strength, Math.sin(angle) * strength};
    }

    private final float startSize, endSize;

    protected SmogParticle(ClientLevel level, double x, double y, double z, double xa, double ya, double za, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        this.hasPhysics = false;
        this.gravity = 0;
        this.friction = 1.0F;
        this.xd = xa;
        this.yd = ya;
        this.zd = za;
        this.lifetime = 480 + this.random.nextInt(220);
        this.startSize = 1.4F + this.random.nextFloat() * 0.6F;
        this.endSize = 4.0F + this.random.nextFloat() * 1.5F;
        this.quadSize = this.startSize;
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
        // dirty brown-grey, some puffs near black
        float shade = this.random.nextInt(4) == 0 ? 0.13F + this.random.nextFloat() * 0.06F : 0.26F + this.random.nextFloat() * 0.1F;
        this.setColor(shade * 1.08F, shade, shade * 0.88F);
        this.setAlpha(0.82F);
        live++;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        // shoots up, slows to a hang; drifts and spreads downwind more and more as it rises
        this.yd *= 0.985;
        float t = this.age / (float) this.lifetime;
        double[] wind = wind(this.level.getGameTime());
        this.xd = this.xd * 0.97 + wind[0] * t * 0.03 * 33 + (this.random.nextFloat() - 0.5F) * 0.004;
        this.zd = this.zd * 0.97 + wind[1] * t * 0.03 * 33 + (this.random.nextFloat() - 0.5F) * 0.004;
        this.roll += 0.004F;
        this.move(this.xd, this.yd, this.zd);
        if (this.age > this.lifetime - 120) this.alpha = Math.max(0, this.alpha - 0.82F / 120);
    }

    @Override
    public float getQuadSize(float partialTicks) {
        float t = Mth.clamp((this.age + partialTicks) / this.lifetime, 0, 1);
        return Mth.lerp((float) Math.sqrt(t), this.startSize, this.endSize);
    }

    @Override
    public void remove() {
        if (!this.removed) live--;
        super.remove();
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public @Nullable Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z,
                                                 double xAux, double yAux, double zAux, RandomSource random) {
            if (live >= MAX_LIVE) return null;
            return new SmogParticle(level, x, y, z, xAux, yAux, zAux, this.sprites.get(random));
        }
    }
}
