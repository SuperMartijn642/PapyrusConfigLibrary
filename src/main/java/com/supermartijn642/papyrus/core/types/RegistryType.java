package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.List;

/**
 * Entries of a registry, written as the id string. Ids that aren't registered are kept; {@link #checkLoaded} reports
 * them.
 */
public final class RegistryType<T> implements ValueType<ResourceKey<T>> {

    private final ResourceKey<? extends Registry<T>> registry;

    public RegistryType(ResourceKey<? extends Registry<T>> registry){
        this.registry = registry;
    }

    @Override
    public String getId(){
        return "papyrus:registry";
    }

    public ResourceKey<? extends Registry<T>> getRegistry(){
        return this.registry;
    }

    @Override
    public ConfigElement write(ResourceKey<T> value){
        return ConfigElement.of(value.identifier().toString());
    }

    @Override
    public ResourceKey<T> read(ConfigElement element) throws InvalidValueException{
        return this.parseText(Elements.readString(element));
    }

    @Override
    public void encode(ResourceKey<T> value, PapyrusBuffer buffer){
        buffer.writeString(value.identifier().toString());
    }

    @Override
    public ResourceKey<T> decode(PapyrusBuffer buffer) throws InvalidValueException{
        return this.parseText(buffer.readString());
    }

    @Override
    public ResourceKey<T> correct(ResourceKey<T> value){
        return value;
    }

    @Override
    public List<Message> checkLoaded(ResourceKey<T> value){
        Registry<T> registry = RegistryLookup.find(this.registry);
        if(registry != null && !registry.containsKey(value.identifier()))
            return List.of(Message.translatable("papyrus.type.registry.unknown", "'%s' doesn't exist in the registry '%s'", value.identifier(), this.registry.identifier()));
        return List.of();
    }

    @Override
    public String toText(ResourceKey<T> value){
        return value.identifier().toString();
    }

    @Override
    public ResourceKey<T> parseText(String text) throws InvalidValueException{
        return ResourceKey.create(this.registry, IdentifierType.parse(text));
    }

    @Override
    public String getHint(){
        return "Format: namespace:path, an entry of " + this.registry.identifier();
    }
}
