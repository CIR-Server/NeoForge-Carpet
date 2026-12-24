package neoforge_carpet.script.utils;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;

import javax.annotation.Nullable;

public class ParticleParser
{
    private static final Cache<String, ParticleOptions> particleCache =
            CacheBuilder.newBuilder().maximumSize(1024).build();

    private static ParticleOptions parseParticle(String name, RegistryAccess lookup)
    {
        try
        {
            return ParticleArgument.readParticle(new StringReader(name), lookup);
        }
        catch (CommandSyntaxException e)
        {
            throw new IllegalArgumentException("No such particle: " + name);
        }
    }

    @Nullable
    public static ParticleOptions getEffect(@Nullable String name, RegistryAccess lookup)
    {
        if (name == null)
        {
            return null;
        }
        ParticleOptions effect = particleCache.getIfPresent(name);
        if (effect == null)
        {
            effect = parseParticle(name, lookup);
            particleCache.put(name, effect);
        }
        return effect;
    }

    public static void resetCache()
    {
        particleCache.invalidateAll();
    }
}
