package com.achat.orders.serialization;

import com.achat.orders.commands.CreateOrderCommand;
import com.achat.orders.events.OrderCreatedEvent;
import com.achat.orders.readmodel.OrderListResponse;
import com.achat.orders.readmodel.OrderView;
import org.axonframework.serialization.SerializedObject;
import org.axonframework.serialization.json.JacksonSerializer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AxonRecordSerializationTest {
    private final JacksonSerializer serializer = JacksonSerializer.builder().build();

    @Test
    void roundTripsCommandAndEventRecords() {
        CreateOrderCommand command = new CreateOrderCommand("order-1", "p-1", 2);
        OrderCreatedEvent event = new OrderCreatedEvent("order-1", "p-1", 2);
        OrderView view = new OrderView("order-1", "p-1", 2, "CREATED", Instant.parse("2026-11-25T15:00:00Z"));
        OrderListResponse response = new OrderListResponse(List.of(view));

        assertEquals(command, roundTrip(command));
        assertEquals(event, roundTrip(event));
        assertEquals(view, roundTrip(view));
        assertEquals(response, roundTrip(response));
    }

    private Object roundTrip(Object value) {
        SerializedObject<byte[]> serialized = serializer.serialize(value, byte[].class);
        return serializer.deserialize(serialized);
    }
}
