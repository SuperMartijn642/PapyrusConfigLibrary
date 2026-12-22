package com.supermartijn642.papyrus.core.screen.widget;

import java.util.function.Predicate;

/**
 * The text, cursor and selection of a text field, without drawing: inserting replaces the selection, word moves stop
 * at word boundaries, the filter rejects edits, the length is capped. Positions are char indices; surrogate pairs move
 * as one.
 */
public final class TextModel {

    public static final int DEFAULT_MAX_LENGTH = 32767;
    private static final int SECTION_SIGN = 167;

    private String text = "";
    private int cursor, anchor;
    private int maxLength = DEFAULT_MAX_LENGTH;
    private Predicate<String> filter = text -> true;

    public TextModel(){
    }

    public String getText(){
        return this.text;
    }

    /**
     * Replaces the text, putting the cursor at the end without a selection. Longer text is cut to the maximum length;
     * the filter isn't applied, since this is for setting values from outside.
     */
    public void setText(String text){
        if(text == null)
            text = "";
        this.text = this.cut(text, this.maxLength);
        this.cursor = this.text.length();
        this.anchor = this.cursor;
    }

    public void setMaxLength(int maxLength){
        this.maxLength = Math.max(0, maxLength);
        if(this.text.length() > this.maxLength){
            this.text = this.cut(this.text, this.maxLength);
            this.cursor = Math.min(this.cursor, this.text.length());
            this.anchor = Math.min(this.anchor, this.text.length());
        }
    }

    public int getMaxLength(){
        return this.maxLength;
    }

    /**
     * Edits whose result fails the filter are dropped.
     */
    public void setFilter(Predicate<String> filter){
        this.filter = filter == null ? text -> true : filter;
    }

    public int getCursor(){
        return this.cursor;
    }

    /**
     * The other end of the selection; equal to the cursor when nothing is selected.
     */
    public int getAnchor(){
        return this.anchor;
    }

    public boolean hasSelection(){
        return this.cursor != this.anchor;
    }

    /**
     * The start of the selection, or the cursor when nothing is selected.
     */
    public int getSelectionStart(){
        return Math.min(this.cursor, this.anchor);
    }

    /**
     * The end of the selection, or the cursor when nothing is selected.
     */
    public int getSelectionEnd(){
        return Math.max(this.cursor, this.anchor);
    }

    public String getSelectedText(){
        return this.text.substring(this.getSelectionStart(), this.getSelectionEnd());
    }

    /**
     * @param select whether to extend the selection (Shift) rather than collapse it
     */
    public void moveCursor(int position, boolean select){
        position = Math.max(0, Math.min(this.text.length(), position));
        if(position > 0 && position < this.text.length()
            && Character.isLowSurrogate(this.text.charAt(position)) && Character.isHighSurrogate(this.text.charAt(position - 1)))
            position--;
        this.cursor = position;
        if(!select)
            this.anchor = position;
    }

    /**
     * Moves by characters. Without {@code select}, a selection collapses to its start (moving left) or end (moving
     * right) instead of moving further.
     */
    public void moveByChars(int amount, boolean select){
        if(amount == 0)
            return;
        if(!select && this.hasSelection()){
            this.moveCursor(amount < 0 ? this.getSelectionStart() : this.getSelectionEnd(), false);
            return;
        }
        int position = this.cursor;
        int direction = Integer.signum(amount);
        for(int i = 0; i < Math.abs(amount); i++){
            int next = this.step(position, direction);
            if(next == position)
                break;
            position = next;
        }
        this.moveCursor(position, select);
    }

    public void moveByWords(int amount, boolean select){
        if(amount == 0)
            return;
        int position = this.cursor;
        int direction = Integer.signum(amount);
        for(int i = 0; i < Math.abs(amount); i++){
            int next = this.findWordBoundary(position, direction);
            if(next == position)
                break;
            position = next;
        }
        this.moveCursor(position, select);
    }

    public void selectAll(){
        this.anchor = 0;
        this.cursor = this.text.length();
    }

    /**
     * Selects the word around the position, for double clicks. A run of spaces or of punctuation counts as a word of
     * its own.
     */
    public void selectWord(int position){
        if(this.text.isEmpty())
            return;
        position = Math.max(0, Math.min(this.text.length(), position));
        int reference = position < this.text.length() ? position : this.step(position, -1);
        int type = classOf(this.text.codePointAt(reference));
        int start = reference, end = this.step(reference, 1);
        while(start > 0){
            int previous = this.step(start, -1);
            if(classOf(this.text.codePointAt(previous)) != type)
                break;
            start = previous;
        }
        while(end < this.text.length() && classOf(this.text.codePointAt(end)) == type)
            end = this.step(end, 1);
        this.anchor = start;
        this.cursor = end;
    }

    /**
     * The position one word further in the direction: moving right goes past the rest of the word and the spaces after
     * it, moving left goes past the spaces before the cursor and then the word.
     *
     * @param direction positive for right, negative for left
     */
    public int findWordBoundary(int position, int direction){
        position = Math.max(0, Math.min(this.text.length(), position));
        int length = this.text.length();
        if(direction < 0){
            while(position > 0 && classOf(this.text.codePointBefore(position)) == 0)
                position = this.step(position, -1);
            if(position > 0){
                int type = classOf(this.text.codePointBefore(position));
                while(position > 0 && classOf(this.text.codePointBefore(position)) == type)
                    position = this.step(position, -1);
            }
        }else{
            if(position < length){
                int type = classOf(this.text.codePointAt(position));
                while(position < length && classOf(this.text.codePointAt(position)) == type)
                    position = this.step(position, 1);
            }
            while(position < length && classOf(this.text.codePointAt(position)) == 0)
                position = this.step(position, 1);
        }
        return position;
    }

    /**
     * Replaces the selection with the text. Control characters (line breaks, tabs) are dropped; text that doesn't fit
     * is cut at the maximum length.
     *
     * @return whether the text changed
     */
    public boolean insert(String text){
        String clean = sanitize(text);
        if(clean.isEmpty() && !this.hasSelection())
            return false;
        int start = this.getSelectionStart(), end = this.getSelectionEnd();
        int room = Math.max(0, this.maxLength - (this.text.length() - (end - start)));
        clean = this.cut(clean, room);
        String result = this.text.substring(0, start) + clean + this.text.substring(end);
        if(!this.filter.test(result))
            return false;
        boolean changed = !result.equals(this.text);
        this.text = result;
        this.cursor = start + clean.length();
        this.anchor = this.cursor;
        return changed;
    }

    /**
     * Deletes the selection, or else the chars (or with {@code words} the words) before (negative) or after the
     * cursor.
     *
     * @return whether the text changed
     */
    public boolean delete(int amount, boolean words){
        int start, end;
        if(this.hasSelection()){
            start = this.getSelectionStart();
            end = this.getSelectionEnd();
        }else{
            if(amount == 0)
                return false;
            int position = this.cursor;
            int direction = Integer.signum(amount);
            for(int i = 0; i < Math.abs(amount); i++){
                int next = words ? this.findWordBoundary(position, direction) : this.step(position, direction);
                if(next == position)
                    break;
                position = next;
            }
            if(position == this.cursor)
                return false;
            start = Math.min(position, this.cursor);
            end = Math.max(position, this.cursor);
        }
        String result = this.text.substring(0, start) + this.text.substring(end);
        if(!this.filter.test(result))
            return false;
        this.text = result;
        this.cursor = start;
        this.anchor = start;
        return true;
    }

    private int step(int position, int direction){
        if(direction > 0)
            return position < this.text.length() ? position + Character.charCount(this.text.codePointAt(position)) : position;
        return position > 0 ? position - Character.charCount(this.text.codePointBefore(position)) : position;
    }

    private String cut(String text, int length){
        if(text.length() <= length)
            return text;
        String cut = text.substring(0, length);
        if(!cut.isEmpty() && Character.isHighSurrogate(cut.charAt(cut.length() - 1)))
            cut = cut.substring(0, cut.length() - 1);
        return cut;
    }

    private static String sanitize(String text){
        if(text == null || text.isEmpty())
            return "";
        StringBuilder builder = new StringBuilder(text.length());
        // The section sign starts a formatting code in the game's text, so like vanilla it can't be typed or pasted
        text.codePoints().filter(codePoint -> !Character.isISOControl(codePoint) && codePoint != SECTION_SIGN)
            .forEach(builder::appendCodePoint);
        return builder.toString();
    }

    /**
     * 0 for whitespace, 1 for letters, digits and underscores, 2 for everything else.
     */
    private static int classOf(int codePoint){
        if(Character.isWhitespace(codePoint))
            return 0;
        if(Character.isLetterOrDigit(codePoint) || codePoint == '_')
            return 1;
        return 2;
    }
}
