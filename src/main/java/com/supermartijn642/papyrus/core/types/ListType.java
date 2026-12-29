package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lists of values of one type, written as an array. Problems in an entry are reported with the entry's number.
 */
public final class ListType<E> implements ValueType<List<E>> {

    private static final int MAX_DECODE_SIZE = 1 << 20;
    /**
     * In larger lists, only entries that are the same in every way count as duplicates.
     */
    private static final int MAX_COMPARED_SIZE = 1024;

    private final ValueType<E> elementType;
    private final int minSize;
    private final int maxSize;
    private final boolean noDuplicates;

    public ListType(ValueType<E> elementType, int minSize, int maxSize, boolean noDuplicates){
        if(minSize < 0 || minSize > maxSize)
            throw new IllegalArgumentException("Size range " + minSize + " to " + maxSize + " is invalid!");
        this.elementType = elementType;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.noDuplicates = noDuplicates;
    }

    /**
     * The same list with another type for the entries, which has to read and write the same values.
     */
    public ListType<E> withElementType(ValueType<E> elementType){
        return new ListType<>(elementType, this.minSize, this.maxSize, this.noDuplicates);
    }

    @Override
    public String getId(){
        return "papyrus:list";
    }

    public ValueType<E> getElementType(){
        return this.elementType;
    }

    public int getMinSize(){
        return this.minSize;
    }

    public int getMaxSize(){
        return this.maxSize;
    }

    public boolean isNoDuplicates(){
        return this.noDuplicates;
    }

    @Override
    public ConfigElement write(List<E> value){
        ConfigArray array = new ConfigArray();
        for(E element : value)
            array.add(this.elementType.write(element));
        return array;
    }

    @Override
    public List<E> read(ConfigElement element) throws InvalidValueException{
        if(!element.isArray())
            throw Elements.expected("a list", element);
        List<E> list = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        int index = 0;
        for(ConfigElement entry : element.asArray()){
            index++;
            try{
                list.add(this.elementType.read(entry));
            }catch(InvalidValueException e){
                // Entries that can't be read are left out, so one typo doesn't cost the player the whole list
                problems.add(Message.translatable("papyrus.type.list.entry", "Entry %s: %s", index, e.getReason()).getText());
            }
        }
        if(!problems.isEmpty())
            throw new InvalidValueException(Elements.dropped(problems), list.isEmpty() ? null : List.copyOf(list));
        return List.copyOf(list);
    }

    @Override
    public void encode(List<E> value, PapyrusBuffer buffer){
        buffer.writeVarInt(value.size());
        for(E element : value)
            this.elementType.encode(element, buffer);
    }

    @Override
    public List<E> decode(PapyrusBuffer buffer) throws InvalidValueException{
        int size = buffer.readVarInt();
        if(size < 0 || size > MAX_DECODE_SIZE)
            throw Elements.invalid("papyrus.type.list.size", "The list has too many entries");
        List<E> list = new ArrayList<>(Math.min(size, 1024));
        for(int i = 0; i < size; i++)
            list.add(this.elementType.decode(buffer));
        return List.copyOf(list);
    }

    private boolean contains(List<E> list, int end, E value){
        for(int i = 0; i < end; i++){
            if(this.elementType.areEqual(list.get(i), value))
                return true;
        }
        return false;
    }

    @Override
    public List<Message> validate(List<E> value){
        List<Message> messages = new ArrayList<>();
        if(value.size() < this.minSize || value.size() > this.maxSize)
            messages.add(this.sizeMessage());
        // Someone may have sent far too many
        if(value.size() > this.maxSize)
            return messages;
        Set<E> seen = new HashSet<>();
        for(int i = 0; i < value.size(); i++){
            for(Message message : this.elementType.validate(value.get(i)))
                messages.add(Message.translatable("papyrus.type.list.entry", "Entry %s: %s", i + 1, message));
            // Comparing each two entries takes too long for large lists, there only those that equal each other are found
            if(this.noDuplicates && (!seen.add(value.get(i)) || value.size() <= MAX_COMPARED_SIZE && this.contains(value, i, value.get(i))))
                messages.add(Message.translatable("papyrus.type.list.duplicate", "Entry %s is a duplicate", i + 1));
        }
        return messages;
    }

    private Message sizeMessage(){
        if(this.maxSize == Integer.MAX_VALUE)
            return Message.translatable("papyrus.type.list.min_size", "Must have at least %s entries", this.minSize);
        return Message.translatable("papyrus.type.list.size_between", "Must have between %s and %s entries", this.minSize, this.maxSize);
    }

    @Override
    public List<E> correct(List<E> value){
        List<E> list = new ArrayList<>();
        for(E element : value){
            E corrected = element;
            if(!this.elementType.validate(element).isEmpty())
                corrected = this.elementType.correct(element);
            if(corrected == null)
                continue;
            if(this.noDuplicates && this.contains(list, list.size(), corrected))
                continue;
            list.add(corrected);
        }
        while(list.size() > this.maxSize)
            list.remove(list.size() - 1);
        if(list.size() < this.minSize)
            return null;
        return List.copyOf(list);
    }

    @Override
    public List<Message> checkLoaded(List<E> value){
        List<Message> messages = new ArrayList<>();
        for(E element : value)
            messages.addAll(this.elementType.checkLoaded(element));
        return messages;
    }

    @Override
    public String toText(List<E> value){
        List<String> pieces = new ArrayList<>();
        for(E element : value)
            pieces.add(Texts.quoteIfNeeded(this.elementType.toText(element)));
        return "[" + String.join(", ", pieces) + "]";
    }

    @Override
    public List<E> parseText(String text) throws InvalidValueException{
        String stripped = Texts.stripBrackets(text, '[', ']').trim();
        if(stripped.isEmpty())
            return List.of();
        List<E> list = new ArrayList<>();
        int index = 0;
        for(String piece : Texts.split(stripped, ',')){
            index++;
            try{
                list.add(this.elementType.parseText(Texts.unquote(piece)));
            }catch(InvalidValueException e){
                throw Elements.invalid("papyrus.type.list.entry", "Entry %s: %s", index, e.getReason());
            }
        }
        return List.copyOf(list);
    }

    @Override
    public String getHint(){
        List<String> parts = new ArrayList<>();
        String elementHint = this.elementType.getHint();
        if(elementHint != null)
            parts.add("Entries: " + elementHint);
        if(this.minSize > 0 || this.maxSize < Integer.MAX_VALUE){
            if(this.maxSize == Integer.MAX_VALUE)
                parts.add("At least " + this.minSize + " entries");
            else
                parts.add("Size: " + this.minSize + " to " + this.maxSize);
        }
        if(this.noDuplicates)
            parts.add("No duplicates");
        return parts.isEmpty() ? null : String.join(". ", parts);
    }

    @Override
    public boolean areEqual(List<E> a, List<E> b){
        if(a.size() != b.size())
            return false;
        for(int i = 0; i < a.size(); i++){
            if(!this.elementType.areEqual(a.get(i), b.get(i)))
                return false;
        }
        return true;
    }
}
