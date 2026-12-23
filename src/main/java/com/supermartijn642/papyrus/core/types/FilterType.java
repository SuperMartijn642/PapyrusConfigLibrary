package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.Filter;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Filters, written as an array of ids, {@code #tags} and {@code @modids}. A first entry {@code "!"} makes it a
 * blacklist. A lone string is read as an array of one entry.
 */
public final class FilterType<T> implements ValueType<Filter<T>> {

    private static final int MAX_ENTRIES = 1 << 16;

    private final ResourceKey<? extends Registry<T>> registry;

    public FilterType(ResourceKey<? extends Registry<T>> registry){
        this.registry = registry;
    }

    @Override
    public String getId(){
        return "papyrus:filter";
    }

    public ResourceKey<? extends Registry<T>> getRegistry(){
        return this.registry;
    }

    /**
     * Makes a filter from entries without reading text. Throws an IllegalArgumentException for entries that aren't valid.
     */
    public Filter<T> create(boolean whitelist, List<String> entries){
        return new FilterImpl<>(this.registry, whitelist, entries);
    }

    @Override
    public ConfigElement write(Filter<T> value){
        ConfigArray array = new ConfigArray();
        if(!value.isWhitelist())
            array.add(ConfigElement.of("!"));
        for(String entry : value.getEntries())
            array.add(ConfigElement.of(entry));
        return array;
    }

    @Override
    public Filter<T> read(ConfigElement element) throws InvalidValueException{
        List<String> pieces = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        if(element.isString())
            pieces.add(element.asString());
        else if(element.isArray()){
            for(ConfigElement entry : element.asArray()){
                if(entry.isString())
                    pieces.add(entry.asString());
                else
                    problems.add(Elements.expected("a string", entry).getReason().getText());
            }
        }else
            throw Elements.expected("a list of ids, #tags and @modids", element);

        // Entries that can't be read are left out, so one typo doesn't cost the player the whole filter
        List<Message> skipped = new ArrayList<>();
        Filter<T> filter = this.fromPieces(pieces, skipped);
        for(Message message : skipped)
            problems.add(message.getText());
        if(!problems.isEmpty())
            throw new InvalidValueException(Elements.dropped(problems), filter.getEntries().isEmpty() ? null : filter);
        return filter;
    }

    private Filter<T> fromPieces(List<String> pieces){
        return this.fromPieces(pieces, null);
    }

    private Filter<T> fromPieces(List<String> pieces, List<Message> skipped){
        boolean whitelist = true;
        List<String> entries = new ArrayList<>(pieces);
        if(!entries.isEmpty() && entries.get(0).trim().startsWith("!")){
            whitelist = false;
            String first = entries.get(0).trim().substring(1).trim();
            if(first.isEmpty())
                entries.remove(0);
            else
                entries.set(0, first);
        }
        return new FilterImpl<>(this.registry, whitelist, entries, skipped);
    }

    @Override
    public void encode(Filter<T> value, PapyrusBuffer buffer){
        buffer.writeBoolean(value.isWhitelist());
        List<String> entries = value.getEntries();
        buffer.writeVarInt(entries.size());
        for(String entry : entries)
            buffer.writeString(entry);
    }

    @Override
    public Filter<T> decode(PapyrusBuffer buffer) throws InvalidValueException{
        boolean whitelist = buffer.readBoolean();
        int size = buffer.readVarInt();
        if(size < 0 || size > MAX_ENTRIES)
            throw Elements.invalid("papyrus.type.filter.size", "The filter has too many entries");
        List<String> entries = new ArrayList<>(size);
        for(int i = 0; i < size; i++)
            entries.add(buffer.readString());
        return this.create(whitelist, entries);
    }

    @Override
    public Filter<T> correct(Filter<T> value){
        return value;
    }

    @Override
    public List<Message> checkLoaded(Filter<T> value){
        List<Message> messages = new ArrayList<>();
        Registry<T> registry = RegistryLookup.find(this.registry);
        if(registry == null)
            return messages;
        for(ResourceLocation id : value.getIds()){
            if(!registry.containsKey(id))
                messages.add(Message.translatable("papyrus.type.registry.unknown", "'%s' doesn't exist in the registry '%s'", id, this.registry.location()));
        }
        // Tags only exist once a world's data is loaded
        if(RegistryLookup.hasAccess()){
            for(TagKey<T> tag : value.getTags()){
                if(registry.getTag(tag).isEmpty())
                    messages.add(Message.translatable("papyrus.type.tag.unknown", "The tag '#%s' doesn't exist in the registry '%s'", tag.location(), this.registry.location()));
            }
        }
        return messages;
    }

    @Override
    public String toText(Filter<T> value){
        List<String> pieces = new ArrayList<>();
        if(!value.isWhitelist())
            pieces.add("!");
        pieces.addAll(value.getEntries());
        return String.join(", ", pieces);
    }

    @Override
    public Filter<T> parseText(String text) throws InvalidValueException{
        String stripped = Texts.stripBrackets(text, '[', ']').trim();
        if(stripped.isEmpty())
            return this.create(true, List.of());
        List<String> pieces = new ArrayList<>();
        for(String piece : Texts.split(stripped, ',')){
            String entry = Texts.unquote(piece);
            // A trailing comma leaves an empty piece
            if(!entry.isBlank())
                pieces.add(entry);
        }
        return this.fromPieces(pieces);
    }

    @Override
    public String getHint(){
        return "Entries: ids (minecraft:stone), tags (#c:ores) and mod ids (@create). Start with \"!\" to refuse these entries instead of allowing them";
    }

    @Override
    public boolean areEqual(Filter<T> a, Filter<T> b){
        return a.isWhitelist() == b.isWhitelist() && a.getRegistry().equals(b.getRegistry())
            && Set.copyOf(a.getEntries()).equals(Set.copyOf(b.getEntries()));
    }
}
