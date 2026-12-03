package br.com.estoque.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LotAllocatorTest {

    @Test
    void consumesLotsInTheGivenOrder() {
        var lots = List.of(
                new LotAllocator.Lot(4, "A", 3),
                new LotAllocator.Lot(9, "B", 8));

        var result = LotAllocator.allocate(lots, 7);

        assertEquals(List.of(
                new LotAllocator.Allocation(4, "A", 3),
                new LotAllocator.Allocation(9, "B", 4)), result);
    }

    @Test
    void rejectsInsufficientStockWithoutPartialAllocation() {
        var lots = List.of(new LotAllocator.Lot(1, "A", 2));

        var error = assertThrows(IllegalArgumentException.class, () -> LotAllocator.allocate(lots, 3));

        assertTrue(error.getMessage().contains("Disponivel: 2"));
    }

    // Exercicio 1 (EXERCICIOS.md): escreva os testes que faltam aqui.
}
