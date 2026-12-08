package dev.alencar.anchor.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class OutboxService {

    private final JdbcTemplate jdbcTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final AtomicBoolean brokerDown = new AtomicBoolean(false);

    @Autowired
    public OutboxService(JdbcTemplate jdbcTemplate, KafkaTemplate<String, String> kafkaTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public int createOrderBurst(int count) {
        for (int i = 1; i <= count; i++) {
            String customerRef = "cust-" + UUID.randomUUID().toString().substring(0, 8);

            Long orderId = jdbcTemplate.queryForObject("INSERT INTO orders (customer_ref, amount, status) VALUES (?, ?, 'CREATED') RETURNING id",
                    Long.class, customerRef, 99.90);
            if (orderId == null) {
                throw new RuntimeException("Failed to create order");
            }

            Map<String, Object> event = new HashMap<>();
            event.put("aggregate_id", orderId);
            event.put("payload_json", "{\"orderId\": " + orderId + "}");
            String idempotencyKey = UUID.randomUUID().toString();
            jdbcTemplate.update(
                    "INSERT INTO outbox_events (aggregate_id, payload_json, status, idempotency_key) VALUES (?, ?, 'PENDING', ?)",
                    orderId, event.get("payload_json"), idempotencyKey);
        }

        return count;
    }

    public boolean setBrokerDown(boolean down) {
        brokerDown.set(down);
        return down;
    }

    @Scheduled(fixedDelay = 1500)
    public void relayPendingEvents() {
        if (brokerDown.get()) {
            return;
        }

        List<Map<String, Object>> pendingEvents = jdbcTemplate.queryForList("SELECT * FROM outbox_events WHERE status = 'PENDING' ORDER BY id ASC");
        int lostEvents = 0;

        for (Map<String, Object> event : pendingEvents) {
            String idempotencyKey = (String) event.get("idempotency_key");
            String payloadJson = (String) event.get("payload_json");

            try {
                kafkaTemplate.send("orders.events", idempotencyKey, payloadJson);
                jdbcTemplate.update(
                        "UPDATE outbox_events SET status = 'SENT', attempts = attempts + 1 WHERE id = ?", String.valueOf(event.get("id")), Integer.class);
            } catch (Exception e) {
                lostEvents++;
                continue;
            }
        }

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalOrders", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class));
        metrics.put("pendingOutbox", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE status = 'PENDING'", Integer.class));
        metrics.put("deliveredKafka", jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE status = 'SENT' AND attempts < 3", Integer.class
            ));
        metrics.put("brokerDown", brokerDown.get());
        metrics.put("lostEvents", lostEvents);

        List<Map<String, Object>> last25Events = jdbcTemplate.queryForList(
                "SELECT * FROM outbox_events ORDER BY id DESC LIMIT 25"
        );
        metrics.put("last25Events", last25Events);
    }

    public Map<String, Object> getMetrics() {
        return new HashMap<>(Map.of(
            "totalOrders", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class),
            "pendingOutbox", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE status = 'PENDING'", Integer.class),
            "deliveredKafka", jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE status = 'SENT' AND attempts < 3", Integer.class
            ),
            "brokerDown", brokerDown.get(),
            "lostEvents", 0,
            "last25Events", jdbcTemplate.queryForList(
                    "SELECT * FROM outbox_events ORDER BY id DESC LIMIT 25"
                )
        ));
    }
}