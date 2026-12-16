package ua.garage.lelviv.ai.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Builder;

@Builder
public record OllamaChatRequest(String model, List<Message> messages, Boolean stream, Boolean think, Options options) {

    @Builder
    public record Message(String role, String content) {}

    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Options(
            Double temperature, @JsonProperty("num_predict") Integer numPredict) {}
}
