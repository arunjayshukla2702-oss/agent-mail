package com.bank.mail;

import com.bank.mail.llm.gateway.GenerationRequest;
import com.bank.mail.llm.gateway.ChatMessage;
import com.bank.mail.llm.gateway.StubLlmGateway;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Golden-set classification eval (§14.4). Runs the offline deterministic engine
 * over {@code /golden-set/v1.jsonl} and fails CI if category accuracy regresses
 * below the baseline — so a taxonomy / prompt change cannot silently degrade
 * classification. The full eval against the configured LLM provider runs the same
 * cases through the real gateway; this offline gate needs no DB or network.
 */
class GoldenSetEvalTest {

    private static final double MIN_ACCURACY = 0.75;

    @Test
    void offlineClassifierMeetsGoldenSetBaseline() throws Exception {
        Path file = locate();
        List<String> lines = Files.readAllLines(file).stream().filter(l -> !l.isBlank()).toList();
        assertThat(lines).hasSizeGreaterThanOrEqualTo(15);

        ObjectMapper mapper = new ObjectMapper();
        StubLlmGateway engine = new StubLlmGateway(mapper);

        int correct = 0;
        for (String line : lines) {
            JsonNode c = mapper.readTree(line);
            String input = c.get("input").asText();
            String expected = c.get("category").asText();
            GenerationRequest req = new GenerationRequest("CLASSIFY",
                    List.of(ChatMessage.system("classify"), ChatMessage.user(input)), 256, 0.0);
            String json = engine.generate(req).text();
            String actual = mapper.readTree(json).path("category_code").asText();
            if (expected.equals(actual)) {
                correct++;
            }
        }
        double accuracy = (double) correct / lines.size();
        assertThat(accuracy)
                .as("golden-set category accuracy %d/%d", correct, lines.size())
                .isGreaterThanOrEqualTo(MIN_ACCURACY);
    }

    private Path locate() {
        for (Path p : new Path[] {Path.of("../golden-set/v1.jsonl"), Path.of("golden-set/v1.jsonl")}) {
            if (Files.exists(p)) {
                return p;
            }
        }
        throw new IllegalStateException("golden-set/v1.jsonl not found");
    }
}
