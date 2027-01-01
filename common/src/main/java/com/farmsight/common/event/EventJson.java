package com.farmsight.common.event;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Turns events into JSON text and back, without rounding amounts of money. */
public class EventJson {

  private final JsonMapper mapper;

  public EventJson(JsonMapper mapper) {
    // By default Jackson reads decimals in a JsonNode as double, which rounds large amounts.
    this.mapper =
        mapper.rebuild().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();
  }

  public String write(EventEnvelope event) {
    return mapper.writeValueAsString(event);
  }

  /** Throws a {@code JacksonException} if the text is not a complete event. */
  public EventEnvelope read(String json) {
    return mapper.readValue(json, EventEnvelope.class);
  }

  public JsonNode toData(Object value) {
    return mapper.valueToTree(value);
  }

  public <T> T dataAs(EventEnvelope event, Class<T> type) {
    return mapper.treeToValue(event.data(), type);
  }
}
