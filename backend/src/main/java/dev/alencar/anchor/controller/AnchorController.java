package dev.alencar.anchor.controller;

import java.util.Map;

import dev.alencar.anchor.service.OutboxService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AnchorController {

    private final OutboxService outboxService;

    @Autowired
    public AnchorController(OutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @PostMapping("/orders/burst")
    public ResponseEntity<Void> createOrderBurst(@RequestParam int count) {
        outboxService.createOrderBurst(count);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/chaos/broker")
    public ResponseEntity<Void> setBrokerDown(@RequestParam boolean down) {
        outboxService.setBrokerDown(down);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getMetrics() {
        Map<String, Object> metrics = outboxService.getMetrics();
        return ResponseEntity.ok(metrics);
    }
}