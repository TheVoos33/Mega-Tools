package com.thevoos.megatools.tool;

import net.minecraft.util.Util;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side state of the Mega Tool poke animation, with no client-only imports so common code can trigger it.
 *
 * <p>The tilt turns the tool about 90 degrees forward while left click is held or a jab is queued. Each block
 * break or hit queues a jab, which starts only once the tilt is complete. A swing that starts right after the
 * use key was pressed is a right-click swing and plays the normal swing instead (see {@link #isUseSwing}).
 *
 * <p>The local player is driven by input; other players by {@code MegaToolPokePayload}, staying tilted for
 * {@link #REMOTE_HOLD_MS} after each poke.
 */
public final class MegaToolPoke
{
    /** Time to tilt 90 degrees, in milliseconds. */
    public static final long TILT_MS = 120;
    /** Duration of one jab, in milliseconds. */
    public static final long THRUST_MS = 220;
    /** Progress a running jab must reach before another is queued, so fast breaking reads as a steady prod. */
    private static final float RESTART_AT = 0.6F;
    /** Minimum time the tool stays tilted after a click: one full tilt and jab. */
    private static final long CLICK_HOLD_MS = TILT_MS + THRUST_MS + 80;
    /** How long other players stay tilted after their last poke. */
    private static final long REMOTE_HOLD_MS = 700;
    private static final long NEVER = Long.MIN_VALUE / 4;
    /** Other players' states are forgotten after this long without a poke. */
    private static final long REMOTE_FORGET_MS = 30_000;
    private static long lastPrune;

    /** Animation state of one player. */
    public static final class State
    {
        private float tilt;
        private long lastUpdate = -1;
        private long thrustStart = NEVER;
        private boolean jabPending;
        private long lastPoke = NEVER;
        private long holdUntil = NEVER;

        /** Returns the raw tilt from 0 to 1. */
        public float tilt()
        {
            return tilt;
        }

        /** Returns the current jab offset from 0 to 1, or 0 when no jab is playing. */
        public float thrust()
        {
            float progress = thrustProgress(Util.getMillis());
            return progress < 0.0F ? 0.0F : (float) Math.sin(Math.PI * progress);
        }

        private float thrustProgress(long now)
        {
            if (thrustStart == NEVER)
                return -1.0F;
            long elapsed = now - thrustStart;
            return elapsed >= THRUST_MS ? -1.0F : elapsed / (float) THRUST_MS;
        }

        private void trigger(long now)
        {
            if (jabPending)
                return; // one is already waiting for the tilt
            float running = thrustProgress(now);
            if (running >= 0.0F && running < RESTART_AT)
                return; // let the current jab finish
            jabPending = true; // starts in update() once fully tilted
        }

        private void update(long now, boolean wantTilt)
        {
            long dt = lastUpdate < 0 ? 0 : Math.min(now - lastUpdate, 100);
            lastUpdate = now;
            boolean jabPlaying = thrustProgress(now) >= 0.0F;
            float target = wantTilt || jabPending || jabPlaying || now < holdUntil ? 1.0F : 0.0F;
            float step = dt / (float) TILT_MS;
            tilt = target > tilt ? Math.min(target, tilt + step) : Math.max(target, tilt - step);

            if (jabPending && tilt >= 1.0F)
            {
                jabPending = false;
                thrustStart = now;
            }
        }
    }

    /** A swing starting this soon after the use key counts as a right-click swing. */
    private static final long USE_SWING_WINDOW_MS = 150;
    private static long useInputAt = NEVER;
    private static boolean useSwing;

    private static final State LOCAL = new State();
    private static final Map<Integer, State> REMOTE = new HashMap<>();

    private MegaToolPoke() {}

    /** Queues a jab for a block break or hit by the local player. */
    public static void triggerLocal()
    {
        LOCAL.trigger(Util.getMillis());
    }

    /** Keeps the tool tilted for at least {@link #CLICK_HOLD_MS} after an attack button press. */
    public static void pressLocal()
    {
        LOCAL.holdUntil = Util.getMillis() + CLICK_HOLD_MS;
    }

    /** Advances and returns the local state; {@code wantTilt} is whether left click is held. */
    public static State updateLocal(boolean wantTilt)
    {
        LOCAL.update(Util.getMillis(), wantTilt);
        return LOCAL;
    }

    /** Records that the use key was just processed with the Mega Tool. */
    public static void markUseInput()
    {
        useInputAt = Util.getMillis();
    }

    /** Records that the attack key was processed; later swings belong to mining or hitting. */
    public static void markAttackInput()
    {
        useSwing = false;
    }

    /** Called when the local player starts a main-hand swing with the Mega Tool. */
    public static void onLocalSwing()
    {
        useSwing = Util.getMillis() - useInputAt <= USE_SWING_WINDOW_MS;
    }

    /** Returns whether the current local swing comes from a right-click ability. */
    public static boolean isUseSwing()
    {
        return useSwing;
    }

    /** Returns the local state without advancing it. */
    public static State peekLocal()
    {
        return LOCAL;
    }

    /** Queues a jab for another player. */
    public static void triggerRemote(int entityId)
    {
        long now = Util.getMillis();
        // Players out of view are never drawn, so updateRemote can't forget them; prune idle states periodically.
        if (now - lastPrune > 5_000)
        {
            lastPrune = now;
            REMOTE.values().removeIf(s -> now - s.lastPoke > REMOTE_FORGET_MS);
        }
        State state = REMOTE.computeIfAbsent(entityId, id -> new State());
        state.lastPoke = now;
        state.trigger(now);
    }

    /** Advances and returns another player's state, or null if they haven't poked recently. */
    public static State updateRemote(int entityId)
    {
        State state = REMOTE.get(entityId);
        if (state == null)
            return null;
        long now = Util.getMillis();
        state.update(now, now - state.lastPoke < REMOTE_HOLD_MS);
        if (state.tilt <= 0.0F && now - state.lastPoke > 5_000)
            REMOTE.remove(entityId);
        return state;
    }

    /** Returns another player's state without advancing it, or null. */
    public static State peekRemote(int entityId)
    {
        return REMOTE.get(entityId);
    }

    /** Clears other players' states when joining a world. */
    public static void clearRemote()
    {
        REMOTE.clear();
    }
}
