package com.supermartijn642.papyrus.core.screen.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * The text, cursor and selection of a multi-line text editor, without drawing. Lines are separated by {@code \n}.
 * Positions are char indices.
 */
public final class LineBuffer {

    private String text = "";
    private int cursor;
    private int anchor;
    private int preferredColumn = -1;

    public String getText(){
        return this.text;
    }

    /**
     * Replaces the text and puts the cursor at the end.
     */
    public void setText(String text){
        this.text = normalize(text);
        this.cursor = this.text.length();
        this.anchor = this.cursor;
        this.preferredColumn = -1;
    }

    private static String normalize(String text){
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    public int getCursor(){
        return this.cursor;
    }

    public int getAnchor(){
        return this.anchor;
    }

    public boolean hasSelection(){
        return this.cursor != this.anchor;
    }

    public String getSelectedText(){
        return this.text.substring(Math.min(this.cursor, this.anchor), Math.max(this.cursor, this.anchor));
    }

    public List<String> getLines(){
        List<String> lines = new ArrayList<>();
        int start = 0;
        while(true){
            int end = this.text.indexOf('\n', start);
            if(end < 0){
                lines.add(this.text.substring(start));
                return lines;
            }
            lines.add(this.text.substring(start, end));
            start = end + 1;
        }
    }

    public int getLineCount(){
        int count = 1;
        for(int i = 0; i < this.text.length(); i++){
            if(this.text.charAt(i) == '\n')
                count++;
        }
        return count;
    }

    /**
     * The line of a position, counted from 0.
     */
    public int lineOf(int position){
        int line = 0;
        for(int i = 0; i < position && i < this.text.length(); i++){
            if(this.text.charAt(i) == '\n')
                line++;
        }
        return line;
    }

    /**
     * The index of the first char of a line.
     */
    public int lineStart(int line){
        int start = 0;
        for(int i = 0; i < line; i++){
            int end = this.text.indexOf('\n', start);
            if(end < 0)
                return this.text.length();
            start = end + 1;
        }
        return start;
    }

    public int lineEnd(int line){
        int end = this.text.indexOf('\n', this.lineStart(line));
        return end < 0 ? this.text.length() : end;
    }

    public int columnOf(int position){
        return position - this.lineStart(this.lineOf(position));
    }

    /**
     * The position at a column of a line, kept inside the line.
     */
    public int positionAt(int line, int column){
        int clamped = Math.max(0, Math.min(this.getLineCount() - 1, line));
        return Math.min(this.lineStart(clamped) + Math.max(0, column), this.lineEnd(clamped));
    }

    public void moveCursor(int position, boolean select){
        this.cursor = Math.max(0, Math.min(this.text.length(), position));
        if(!select)
            this.anchor = this.cursor;
        this.preferredColumn = -1;
    }

    public void moveByChars(int amount, boolean select){
        if(!select && this.hasSelection()){
            this.moveCursor(amount < 0 ? Math.min(this.cursor, this.anchor) : Math.max(this.cursor, this.anchor), false);
            return;
        }
        this.moveCursor(this.cursor + amount, select);
    }

    /**
     * Moves up (negative) or down (positive) by lines, keeping the column the cursor started from.
     */
    public void moveByLines(int amount, boolean select){
        int line = this.lineOf(this.cursor);
        int column = this.preferredColumn >= 0 ? this.preferredColumn : this.columnOf(this.cursor);
        int target = line + amount;
        int position;
        if(target < 0)
            position = 0;
        else if(target >= this.getLineCount())
            position = this.text.length();
        else
            position = this.positionAt(target, column);
        this.cursor = position;
        if(!select)
            this.anchor = position;
        this.preferredColumn = column;
    }

    public void moveToLineStart(boolean select){
        this.moveCursor(this.lineStart(this.lineOf(this.cursor)), select);
    }

    public void moveToLineEnd(boolean select){
        this.moveCursor(this.lineEnd(this.lineOf(this.cursor)), select);
    }

    public void selectAll(){
        this.anchor = 0;
        this.cursor = this.text.length();
    }

    /**
     * Replaces the selection by the text.
     *
     * @param maxLength the longest the whole text may become
     * @return whether the text changed
     */
    public boolean insert(String insertion, int maxLength){
        String cleaned = normalize(insertion);
        int start = Math.min(this.cursor, this.anchor);
        int end = Math.max(this.cursor, this.anchor);
        int room = maxLength - (this.text.length() - (end - start));
        if(room < cleaned.length())
            cleaned = cleaned.substring(0, Math.max(0, room));
        if(cleaned.isEmpty() && start == end)
            return false;
        this.text = this.text.substring(0, start) + cleaned + this.text.substring(end);
        this.cursor = start + cleaned.length();
        this.anchor = this.cursor;
        this.preferredColumn = -1;
        return true;
    }

    /**
     * Deletes the selection, or else the chars before (negative) or after (positive) the cursor.
     *
     * @return whether the text changed
     */
    public boolean delete(int amount){
        if(this.hasSelection())
            return this.insert("", Integer.MAX_VALUE);
        int from = Math.max(0, Math.min(this.text.length(), this.cursor + amount));
        if(from == this.cursor)
            return false;
        this.anchor = from;
        return this.insert("", Integer.MAX_VALUE);
    }
}
