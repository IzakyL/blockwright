package dev.blockwright.agent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Builds a JSON object from alternating keys and values; a null value leaves its key out. */
final class Json {
    private Json() {
    }

    static JsonObject of(Object... pairs) {
        JsonObject json = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            String key = (String) pairs[i];
            Object value = pairs[i + 1];
            if (value instanceof JsonElement element) {
                json.add(key, element);
            } else if (value instanceof Boolean flag) {
                json.addProperty(key, flag);
            } else if (value instanceof Number number) {
                json.addProperty(key, number);
            } else if (value != null) {
                json.addProperty(key, value.toString());
            }
        }
        return json;
    }
}
