package com.supermartijn642.papyrus.neoforge;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class PapyrusValueConditionTest {

    private static DataResult<PapyrusValueCondition> decode(String json){
        JsonElement element = JsonParser.parseString(json);
        return PapyrusValueCondition.CODEC.codec().parse(JsonOps.INSTANCE, element);
    }

    private static String valueOf(String valueJson){
        return decode("{\"mod\": \"x\", \"path\": \"enable_foo\", \"value\": " + valueJson + "}").getOrThrow().value();
    }

    @Test
    public void valueDefaultsToTrue(){
        PapyrusValueCondition condition = decode("{\"mod\": \"x\", \"path\": \"a.b\"}").getOrThrow();
        assertEquals("x", condition.mod());
        assertEquals("a.b", condition.path());
        assertEquals("true", condition.value());
    }

    @Test
    public void valueAcceptsAnyPrimitive(){
        assertEquals("false", valueOf("false"));
        assertEquals("true", valueOf("true"));
        assertEquals("3", valueOf("3"));
        assertEquals("x", valueOf("\"x\""));
        assertEquals("true", valueOf("\"true\""));
    }

    @Test
    public void numbersKeepTheirWrittenForm(){
        assertEquals("3", valueOf("3"));
        assertEquals("2.5", valueOf("2.5"));
        assertNotEquals("3.0", valueOf("3"));
    }

    @Test
    public void valueRejectsArraysAndObjects(){
        assertTrue(decode("{\"mod\": \"x\", \"path\": \"a\", \"value\": {\"a\": 1}}").error().isPresent());
        assertTrue(decode("{\"mod\": \"x\", \"path\": \"a\", \"value\": [1, 2]}").error().isPresent());
    }

    @Test
    public void modAndPathAreRequired(){
        assertTrue(decode("{\"path\": \"a\"}").error().isPresent());
        assertTrue(decode("{\"mod\": \"x\"}").error().isPresent());
    }
}
