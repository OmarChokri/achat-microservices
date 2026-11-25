package com.achat.orders.api;

import com.achat.orders.commands.CancelOrderCommand;
import com.achat.orders.commands.CreateOrderCommand;
import com.achat.orders.queries.FindAllOrdersQuery;
import com.achat.orders.readmodel.OrderListResponse;
import com.achat.orders.readmodel.OrderView;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;

    public OrderController(CommandGateway commandGateway, QueryGateway queryGateway) {
        this.commandGateway = commandGateway;
        this.queryGateway = queryGateway;
    }

    @PostMapping
    public CompletableFuture<ResponseEntity<CreateOrderResponse>> create(
            @Valid @RequestBody CreateOrderRequest request
    ) {
        String orderId = UUID.randomUUID().toString();
        CreateOrderCommand command = new CreateOrderCommand(
                orderId,
                request.productId(),
                request.quantity()
        );

        return commandGateway.<Object>send(command)
                .thenApply(ignored -> ResponseEntity.status(HttpStatus.CREATED)
                        .body(new CreateOrderResponse(orderId, "CREATED")));
    }

    @PostMapping("/{orderId}/cancel")
    public CompletableFuture<ResponseEntity<Void>> cancel(@PathVariable("orderId") String orderId) {
        return commandGateway.<Object>send(new CancelOrderCommand(orderId))
                .thenApply(ignored -> ResponseEntity.noContent().<Void>build())
                .whenComplete((response, failure) -> {
                    if (failure != null) {
                        logger.error("Failed to cancel order {}", orderId, failure);
                    }
                });
    }

    @GetMapping
    public CompletableFuture<List<OrderView>> findAll() {
        return queryGateway.query(
                new FindAllOrdersQuery(),
                ResponseTypes.instanceOf(OrderListResponse.class)
        )
                .thenApply(OrderListResponse::orders)
                .whenComplete((orders, failure) -> {
                    if (failure != null) {
                        logger.error("Failed to query the order projection", failure);
                    }
                });
    }
}
