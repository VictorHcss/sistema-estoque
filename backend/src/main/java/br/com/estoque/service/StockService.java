package br.com.estoque.service;

import br.com.estoque.api.ApiModels.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.sql.PreparedStatement;
import java.util.*;

@Service
public class StockService {
    private final NamedParameterJdbcTemplate db;
    private final ObjectMapper json;

    public StockService(NamedParameterJdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    public List<Product> products() {
        return db.query(
                "SELECT p.id,p.sku,p.name,COALESCE(SUM(l.quantity),0)::int quantity FROM products p LEFT JOIN inventory_lots l ON l.product_id=p.id GROUP BY p.id ORDER BY p.name",
                (r, n) -> new Product(r.getLong("id"), r.getString("sku"), r.getString("name"),
                        r.getInt("quantity")));
    }

    @Transactional
    public Product createProduct(CreateProduct in) {
        String sku = in.sku().trim(), name = in.name().trim();
        long id = db.queryForObject("INSERT INTO products(sku,name) VALUES(:sku,:name) RETURNING id",
                Map.of("sku", sku, "name", name), Long.class);
        return new Product(id, sku, name, 0);
    }

    public List<Movement> movements() {
        return db.query(
                "SELECT m.id,m.product_id,m.lot_id,l.lot_code,m.type,m.quantity,m.reason,m.occurred_at FROM stock_movements m LEFT JOIN inventory_lots l ON l.id=m.lot_id ORDER BY m.occurred_at DESC,m.id DESC LIMIT 200",
                (r, n) -> new Movement(r.getLong("id"), r.getLong("product_id"), (Long) r.getObject("lot_id"),
                        r.getString("lot_code"), r.getString("type"), r.getInt("quantity"), r.getString("reason"),
                        r.getTimestamp("occurred_at").toInstant()));
    }

    @Transactional
    public Operation inbound(String key, Inbound in) {
        validateKey(key);
        lockKey(key);
        String hash = hash("IN|" + in);
        Operation old = replay(key, hash);
        if (old != null)
            return old;
        lockProduct(in.productId());
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("product", in.productId())
                .addValue("code", in.lotCode().trim()).addValue("received", Timestamp.from(in.receivedAt()))
                .addValue("expires", in.expiresOn()).addValue("qty", in.quantity());
        List<Long> found = db.query(
                "SELECT id FROM inventory_lots WHERE product_id=:product AND lot_code=:code FOR UPDATE", p,
                (r, n) -> r.getLong(1));
        long lot;
        if (found.isEmpty())
            lot = db.queryForObject(
                    "INSERT INTO inventory_lots(product_id,lot_code,received_at,expires_on,quantity) VALUES(:product,:code,:received,:expires,:qty) RETURNING id",
                    p, Long.class);
        else {
            lot = found.get(0);
            db.update("UPDATE inventory_lots SET quantity=quantity+:qty WHERE id=:lot", p.addValue("lot", lot));
        }
        db.update(
                "INSERT INTO stock_movements(product_id,lot_id,type,quantity,reason,idempotency_key) VALUES(:product,:lot,'IN',:qty,:reason,:key)",
                p.addValue("lot", lot).addValue("reason", in.reason().trim()).addValue("key", key));
        Operation result = new Operation("IN", in.productId(), in.quantity(),
                List.of(new LotQuantity(lot, in.lotCode().trim(), in.quantity())), false);
        save(key, hash, result);
        return result;
    }

    @Transactional
    public Operation outbound(String key, Outbound in) {
        validateKey(key);
        lockKey(key);
        String hash = hash("OUT|" + in);
        Operation old = replay(key, hash);
        if (old != null)
            return old;
        lockProduct(in.productId());
        // Lotes consumidos em ordem de chegada; a ordem fixa tambem evita deadlock entre transacoes.
        List<Map<String, Object>> lots = db.queryForList(
                "SELECT id,lot_code,quantity FROM inventory_lots WHERE product_id=:product AND quantity>0 AND (expires_on IS NULL OR expires_on>=CURRENT_DATE) ORDER BY received_at ASC,id ASC FOR UPDATE",
                Map.of("product", in.productId()));
        List<LotAllocator.Lot> ordered = lots.stream().map(x -> new LotAllocator.Lot(((Number) x.get("id")).longValue(),
                (String) x.get("lot_code"), ((Number) x.get("quantity")).intValue())).toList();
        List<LotAllocator.Allocation> allocations = LotAllocator.allocate(ordered, in.quantity());
        List<LotQuantity> used = new ArrayList<>();
        for (LotAllocator.Allocation allocation : allocations) {
            long id = allocation.lotId();
            int take = allocation.quantity();
            db.update("UPDATE inventory_lots SET quantity=quantity-:qty WHERE id=:id AND quantity>=:qty",
                    Map.of("qty", take, "id", id));
            db.update(
                    "INSERT INTO stock_movements(product_id,lot_id,type,quantity,reason,idempotency_key) VALUES(:product,:lot,'OUT',:qty,:reason,:key)",
                    new MapSqlParameterSource().addValue("product", in.productId()).addValue("lot", id)
                            .addValue("qty", take).addValue("reason", in.reason().trim()).addValue("key", key));
            used.add(new LotQuantity(id, allocation.lotCode(), take));
        }
        Operation result = new Operation("OUT", in.productId(), in.quantity(), used, false);
        save(key, hash, result);
        return result;
    }

    private void lockProduct(long id) {
        db.query("SELECT id FROM products WHERE id=:id AND active=true FOR UPDATE", Map.of("id", id),
                (r, n) -> r.getLong(1))
                .stream().findFirst().orElseThrow(() -> new NoSuchElementException("Produto nao encontrado."));
    }

    private void lockKey(String key) {
        db.getJdbcTemplate().execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (PreparedStatement statement = connection
                    .prepareStatement("SELECT pg_advisory_xact_lock(hashtextextended(?,0))")) {
                statement.setString(1, key);
                statement.execute();
                return null;
            }
        });
    }

    private Operation replay(String key, String hash) {
        List<Map<String, Object>> rows = db.queryForList(
                "SELECT request_hash,response_body::text response FROM idempotency_records WHERE idempotency_key=:key",
                Map.of("key", key));
        if (rows.isEmpty())
            return null;
        if (!hash.equals(rows.get(0).get("request_hash")))
            throw new IllegalArgumentException("Chave de idempotencia reutilizada com dados diferentes.");
        try {
            Operation o = json.readValue((String) rows.get(0).get("response"), Operation.class);
            return new Operation(o.operation(), o.productId(), o.quantity(), o.lots(), true);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao recuperar resultado idempotente.", e);
        }
    }

    private void save(String key, String hash, Operation result) {
        try {
            db.update(
                    "INSERT INTO idempotency_records(idempotency_key,request_hash,response_body) VALUES(:key,:hash,CAST(:body AS jsonb))",
                    Map.of("key", key, "hash", hash, "body", json.writeValueAsString(result)));
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao registrar idempotencia.", e);
        }
    }

    private String hash(String value) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private void validateKey(String key) {
        if (key == null || key.isBlank() || key.length() > 120)
            throw new IllegalArgumentException("Chave de idempotencia deve ter entre 1 e 120 caracteres.");
    }
}
