package br.com.estoque.api;

import br.com.estoque.service.StockService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static br.com.estoque.api.ApiModels.*;

@RestController
@RequestMapping("/api")
public class StockController {
    private final StockService service;

    public StockController(StockService service) {
        this.service = service;
    }

    @GetMapping("/products")
    public List<Product> products() {
        return service.products();
    }

    @PostMapping("/products")
    public Product create(@Valid @RequestBody CreateProduct input) {
        return service.createProduct(input);
    }

    @PostMapping("/movements/in")
    public Operation inbound(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody Inbound input) {
        return service.inbound(key, input);
    }

    @PostMapping("/movements/out")
    public Operation outbound(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody Outbound input) {
        return service.outbound(key, input);
    }

    @GetMapping("/movements")
    public List<Movement> movements() {
        return service.movements();
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}