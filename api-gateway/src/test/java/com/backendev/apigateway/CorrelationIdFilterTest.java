package com.backendev.apigateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class CorrelationIdFilterTest {

    private static final String HEADER = "X-Correlation-ID";

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void keepsExistingCorrelationIdAndReturnsItInResponse() {
        String correlationId = "existing-correlation-id";
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/test").header(HEADER, correlationId)
        );
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            forwarded.set(current);
            return current.getResponse().setComplete();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        assertThat(forwarded.get().getRequest().getHeaders().getFirst(HEADER))
                .isEqualTo(correlationId);
        assertThat(exchange.getResponse().getHeaders().getFirst(HEADER))
                .isEqualTo(correlationId);
    }

    @Test
    void generatesUuidWhenHeaderIsMissing() {
        assertGeneratedUuid(MockServerWebExchange.from(MockServerHttpRequest.get("/api/test")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void generatesUuidWhenHeaderIsBlank(String blankValue) {
        assertGeneratedUuid(MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/test").header(HEADER, blankValue)
        ));
    }

    @Test
    void hasHighestPrecedenceOrder() {
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }

    private void assertGeneratedUuid(MockServerWebExchange exchange) {
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = current -> {
            forwarded.set(current);
            return current.getResponse().setComplete();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        String forwardedId = forwarded.get().getRequest().getHeaders().getFirst(HEADER);
        String responseId = exchange.getResponse().getHeaders().getFirst(HEADER);

        assertThat(forwardedId).isNotBlank();
        assertThatCode(() -> UUID.fromString(forwardedId)).doesNotThrowAnyException();
        assertThat(responseId).isEqualTo(forwardedId);
    }
}
