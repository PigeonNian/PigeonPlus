package dev.anvilcraft.pigeonplus.rocket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.anvilcraft.pigeonplus.recipe.NozzleJetRecipe;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil.JetPropellant;
import net.minecraft.nbt.CompoundTag;

/** 单级试飞的对称升降曲线。发射前按整趟油门积分备料，返航不依赖地面管网。 */
public record RocketFlight(int height, int halfTicks, double hover, double boost, JetPropellant propellant) {
    private static final double GRAVITY = 0.04;

    public static final Codec<RocketFlight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.fieldOf("Height").forGetter(RocketFlight::height),
        Codec.INT.fieldOf("HalfTicks").forGetter(RocketFlight::halfTicks),
        Codec.DOUBLE.fieldOf("Hover").forGetter(RocketFlight::hover),
        Codec.DOUBLE.fieldOf("Boost").forGetter(RocketFlight::boost),
        Codec.STRING.xmap(JetPropellant::valueOf, JetPropellant::name).fieldOf("Propellant").forGetter(RocketFlight::propellant)
    ).apply(instance, RocketFlight::new));

    public static RocketFlight plan(int height, int tanks, int millibuckets, NozzleJetRecipe recipe) {
        // 以满载起飞质量预留推力，限制最高速度使每刻扫过的高度不超过一格半。
        double mass = 1 + tanks * 0.2 + millibuckets / 64000d;
        double thrust = recipe.momentum() / mass;
        double acceleration = Math.min(GRAVITY, thrust - GRAVITY);
        if (acceleration <= 0) {
            throw new IllegalArgumentException("火箭推力不足");
        }
        int ticks = (int) Math.ceil(Math.max(Math.PI * Math.sqrt(height / (2 * acceleration)), Math.PI * height / 3));
        double boost = height * Math.PI * Math.PI / (2d * ticks * ticks * thrust);
        return new RocketFlight(height, ticks, GRAVITY / thrust, boost, recipe.renderType());
    }

    public int duration() {
        return halfTicks * 2;
    }

    public double altitude(int tick) {
        return height * (1 - Math.cos(Math.PI * tick / halfTicks)) / 2;
    }

    public float throttle(int tick) {
        return (float) Math.clamp(hover + boost * Math.cos(Math.PI * tick / halfTicks), 0, 1);
    }

    public int required(int amount, int interval) {
        // 往返一周的余弦积分为零，油门的平均值就是悬停油门。
        return (int) Math.ceil(amount * hover * duration() / interval);
    }

    public CompoundTag save() {
        CompoundTag data = new CompoundTag();
        data.putInt("Height", height);
        data.putInt("HalfTicks", halfTicks);
        data.putDouble("Hover", hover);
        data.putDouble("Boost", boost);
        data.putString("Propellant", propellant.name());
        return data;
    }

    public static RocketFlight load(CompoundTag data) {
        return new RocketFlight(
            data.getIntOr("Height", 0),
            data.getIntOr("HalfTicks", 0),
            data.getDoubleOr("Hover", 0.0),
            data.getDoubleOr("Boost", 0.0),
            JetPropellant.valueOf(data.getStringOr("Propellant", JetPropellant.KEROSENE.name()))
        );
    }
}
