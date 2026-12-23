package com.supermartijn642.papyrus.fabric;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.core.PapyrusCore;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.ExtraCodecs;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The data condition {@code papyrus:value}: met while the config value at {@code mod} and {@code path} equals {@code value}.
 */
public record PapyrusValueCondition(String mod, String path, String value) implements ResourceCondition {

    /**
     * Any JSON string, number or boolean, as its text: {@code false}, {@code 3} and {@code "3"} are all fine. A number
     * keeps the form it is written in. Arrays and objects are an error.
     */
    private static final Codec<String> VALUE_CODEC = ExtraCodecs.JSON.comapFlatMap(
        element -> element.isJsonPrimitive() ?
            DataResult.success(element.getAsString()) :
            DataResult.<String>error(() -> "Expected a string, number or boolean for 'value', not: " + element),
        JsonPrimitive::new
    );

    public static final MapCodec<PapyrusValueCondition> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.STRING.fieldOf("mod").forGetter(PapyrusValueCondition::mod),
            Codec.STRING.fieldOf("path").forGetter(PapyrusValueCondition::path),
            VALUE_CODEC.optionalFieldOf("value", "true").forGetter(PapyrusValueCondition::value)
        ).apply(instance, PapyrusValueCondition::new)
    );
    public static final ResourceConditionType<PapyrusValueCondition> TYPE = ResourceConditionType.create(ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, "value"), CODEC);

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override
    public boolean test(RegistryOps.RegistryInfoLookup registryInfo){
        ConfigValue<?> configValue = PapyrusCore.findValue(this.mod(), this.path());
        if(configValue == null){
            if(WARNED.add("missing:" + this.mod() + ":" + this.path()))
                PapyrusCore.LOGGER.warn("The data condition 'papyrus:value' refers to the unknown config value '{}' of mod '{}', so it is never met!", this.path(), this.mod());
            return false;
        }
        PapyrusCore.markUsedByDataCondition(configValue);
        return this.matches(configValue);
    }

    private <T> boolean matches(ConfigValue<T> configValue){
        T expected;
        try{
            expected = configValue.getType().parseText(this.value());
        }catch(InvalidValueException e){
            if(WARNED.add("invalid:" + this.mod() + ":" + this.path() + ":" + this.value()))
                PapyrusCore.LOGGER.warn("The data condition 'papyrus:value' expects the invalid value '{}' for config value '{}' of mod '{}', so it is never met: {}", this.value(), this.path(), this.mod(), e.getMessage());
            return false;
        }
        return configValue.getType().areEqual(configValue.get(), expected);
    }

    @Override
    public ResourceConditionType<?> getType(){
        return TYPE;
    }
}
