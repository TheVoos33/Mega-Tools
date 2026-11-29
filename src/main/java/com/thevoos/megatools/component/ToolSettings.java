package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Per-tool settings: a bit mask of ability toggles and the active plate (0 primary, 1 secondary). A flag's
 * bit index is also its tool menu button id.
 */
public record ToolSettings(int flags, int activePlate)
{
    public static final int STRIP  = 1;
    public static final int PATH   = 1 << 1;
    public static final int TILL   = 1 << 2;
    // Support Tool abilities, active only while a Support Tool is in its slot
    public static final int SHEAR  = 1 << 3;
    public static final int BRUSH  = 1 << 4;
    public static final int IGNITE = 1 << 5;
    public static final int DELAYED_BREAK = 1 << 6; // Mega Tool only
    public static final int PLACE_TORCH = 1 << 7;
    /** Held-tool light off. Stored inverted so it defaults to on. */
    public static final int LIGHT_OFF = 1 << 8;

    /** Block breaking off. Stored inverted so it defaults to on. */
    public static final int BREAK_OFF = 1 << 9;
    /** Attacking off. Stored inverted so it defaults to on. */
    public static final int ATTACK_OFF = 1 << 10;

    /** Flags set on a fresh tool. */
    public static final int ALL = STRIP | PATH | TILL | SHEAR | BRUSH | IGNITE | DELAYED_BREAK;

    /** Settings of a fresh tool. */
    public static final ToolSettings DEFAULT = new ToolSettings(ALL, 0);

    public static final Codec<ToolSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("flags", ALL).forGetter(ToolSettings::flags),
            Codec.INT.optionalFieldOf("active_plate", 0).forGetter(ToolSettings::activePlate)
    ).apply(instance, ToolSettings::new));

    public static final StreamCodec<ByteBuf, ToolSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ToolSettings::flags,
            ByteBufCodecs.VAR_INT, ToolSettings::activePlate,
            ToolSettings::new);

    public boolean has(int flag)
    {
        return (flags & flag) != 0;
    }

    public ToolSettings toggle(int flag)
    {
        return new ToolSettings(flags ^ flag, activePlate);
    }

    public ToolSettings withActivePlate(int plate)
    {
        return new ToolSettings(flags, plate);
    }
}
