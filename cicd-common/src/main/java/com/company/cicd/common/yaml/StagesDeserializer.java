package com.company.cicd.common.yaml;

import com.company.cicd.common.model.Stage;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Custom deserializer for stages field that can handle both:
 * 1. List<String> - teacher's format
 * 2. List<Stage> - nested format
 */
public class StagesDeserializer extends JsonDeserializer<Object> {

    @Override
    public Object deserialize(JsonParser p, DeserializationContext ctxt) throws IOException, JsonProcessingException {
        JsonNode node = p.getCodec().readTree(p);
        
        if (node.isArray()) {
            List<Object> result = new ArrayList<>();
            
            for (JsonNode element : node) {
                if (element.isTextual()) {
                    // This is a string (teacher's format)
                    result.add(element.asText());
                } else if (element.isObject()) {
                    // This is a Stage object (nested format)
                    Stage stage = p.getCodec().treeToValue(element, Stage.class);
                    result.add(stage);
                }
            }
            
            return result;
        }
        
        return null;
    }
}
