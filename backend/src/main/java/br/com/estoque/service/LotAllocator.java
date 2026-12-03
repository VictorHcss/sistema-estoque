package br.com.estoque.service;

import java.util.*;

public final class LotAllocator {
    private LotAllocator() {
    }

    public record Lot(long id, String code, int quantity) {
    }

    public record Allocation(long lotId, String lotCode, int quantity) {
    }

    public static List<Allocation> allocate(List<Lot> orderedLots, int requested) {
        if (requested <= 0)
            throw new IllegalArgumentException("Quantidade deve ser maior que zero.");
        int available = orderedLots.stream().mapToInt(Lot::quantity).sum();
        if (available < requested)
            throw new IllegalArgumentException("Estoque insuficiente. Disponivel: " + available + ".");
        int remaining = requested;
        List<Allocation> allocations = new ArrayList<>();
        for (Lot lot : orderedLots) {
            if (remaining == 0)
                break;
            if (lot.quantity() <= 0)
                continue;
            int take = Math.min(remaining, lot.quantity());
            allocations.add(new Allocation(lot.id(), lot.code(), take));
            remaining -= take;
        }
        return List.copyOf(allocations);
    }
}