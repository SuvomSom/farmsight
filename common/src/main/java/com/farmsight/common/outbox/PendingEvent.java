package com.farmsight.common.outbox;

import java.util.UUID;

/** A row of {@code outbox_events} that has not been sent yet. */
record PendingEvent(
    long position, UUID eventId, String topic, String eventKey, String requestId, String event) {}
