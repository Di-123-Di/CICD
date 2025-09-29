package com.company.cicd.common.yaml;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

public class YamlParserPrivateMethodsTest {

    @Test
    void extractMeaningfulMessage_variants_coverAllBranches() throws Exception {
        YamlParser parser = new YamlParser();

        Method extract = YamlParser.class.getDeclaredMethod("extractMeaningfulMessage", Exception.class);
        extract.setAccessible(true);

        // null message fallback
        Exception nullMsg = new Exception((String) null);
        String resNull = (String) extract.invoke(parser, nullMsg);
        assertThat(resNull).contains("Unknown");

        // Cannot deserialize value -> type mismatch path (without pattern)
        Exception typeMsg = new Exception("Cannot deserialize value of type `java.util.List` from Boolean value (token) ");
        String resType = (String) extract.invoke(parser, typeMsg);
        assertThat(resType.toLowerCase()).contains("type");

        // Unrecognized field path
        Exception unrec = new Exception("Unrecognized field \"bad\" (class X), not marked as ignorable");
        String resUnrec = (String) extract.invoke(parser, unrec);
        assertThat(resUnrec).contains("bad");

        // Missing required creator property path
        Exception miss = new Exception("Missing required creator property 'name' (index 0)");
        String resMiss = (String) extract.invoke(parser, miss);
        assertThat(resMiss).contains("name");

        // Unexpected character path
        Exception unexpected = new Exception("Unexpected character ('\\n' (code 10))");
        String resUnexpected = (String) extract.invoke(parser, unexpected);
        assertThat(resUnexpected.toLowerCase()).contains("invalid yaml");

        // Duplicate key path
        Exception dup = new Exception("Duplicate key: stages");
        String resDup = (String) extract.invoke(parser, dup);
        assertThat(resDup.toLowerCase()).contains("duplicate key");
    }

    @Test
    void extractTypeMismatch_and_unrecognized_and_missingField_helpers() throws Exception {
        YamlParser parser = new YamlParser();

        Method typeHelper = YamlParser.class.getDeclaredMethod("extractTypeMismatchMessage", String.class);
        typeHelper.setAccessible(true);
        String typeMsg = (String) typeHelper.invoke(parser, "Cannot deserialize value of type `java.lang.String` from String \"3\": not a valid representation");
        assertThat(typeMsg).contains("java.lang.String").contains("3");

        Method unrecHelper = YamlParser.class.getDeclaredMethod("extractUnrecognizedFieldMessage", String.class);
        unrecHelper.setAccessible(true);
        String unrec = (String) unrecHelper.invoke(parser, "Unrecognized field \"invalidField\" (class X)");
        assertThat(unrec).contains("invalidField");

        Method missHelper = YamlParser.class.getDeclaredMethod("extractMissingFieldMessage", String.class);
        missHelper.setAccessible(true);
        String miss = (String) missHelper.invoke(parser, "Missing required creator property 'id' (index 0)");
        assertThat(miss).contains("id");
    }
}


