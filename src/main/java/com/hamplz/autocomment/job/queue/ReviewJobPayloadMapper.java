package com.hamplz.autocomment.job.queue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class ReviewJobPayloadMapper {

    private static final String SERIALIZE_ERROR_MESSAGE = "Failed to serialize review job";
    private static final String DESERIALIZE_ERROR_MESSAGE = "Failed to deserialize review job";

    private final ObjectMapper objectMapper;

    public ReviewJobPayloadMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String serialize(ReviewJob job) {
        try {
            return objectMapper.writeValueAsString(job);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(SERIALIZE_ERROR_MESSAGE, e);
        }
    }

    public ReviewJob deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, ReviewJob.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(DESERIALIZE_ERROR_MESSAGE, e);
        }
    }
}
