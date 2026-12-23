package com.twiggy;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the expected results in testdata/golden. The Python prototype of the rules made them from the real dataset. */
public final class Golden {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public static Stream<JsonNode> cases(String file) {
        return JSON.readTree(Path.of("testdata/golden", file + ".json").toFile()).get("cases").valueStream();
    }

    public static List<String> strings(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private Golden() {}
}
