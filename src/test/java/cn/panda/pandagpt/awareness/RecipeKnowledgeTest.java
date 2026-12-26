package cn.panda.pandagpt.awareness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.junit.jupiter.api.Test;

class RecipeKnowledgeTest {
    @Test
    void candidateIndexFiltersByMaterialsAndCursorResumesAfterBoundedScan() {
        var server = mock(Server.class);
        var recipe = mock(ShapelessRecipe.class);
        var input = mock(RecipeChoice.MaterialChoice.class);
        var item = mock(ItemStack.class);
        when(item.getType()).thenReturn(Material.IRON_INGOT);
        when(item.getAmount()).thenReturn(1);
        when(item.clone()).thenReturn(item);
        when(input.getChoices()).thenReturn(List.of(Material.IRON_INGOT));
        when(input.test(item)).thenReturn(true);
        when(recipe.getChoiceList()).thenReturn(List.of(input));
        when(recipe.getKey()).thenReturn(NamespacedKey.minecraft("test"));
        when(recipe.getResult()).thenReturn(item);
        when(server.recipeIterator())
                .thenReturn(java.util.Collections.<Recipe>nCopies(129, recipe).iterator());
        var index = new RecipeKnowledge(server);
        var empty = index.page(new ItemStack[0], 200, 0, () -> true);
        assertEquals(0, empty.checked());
        assertEquals(-1, empty.nextOffset());
        ItemStack[] stock = {item};
        var first = index.page(stock, 200, 0, () -> true);
        assertEquals(128, first.matches().size());
        assertEquals(128, first.nextOffset());
        var next = index.page(stock, 200, first.nextOffset(), () -> true);
        assertEquals(1, next.matches().size());
        assertEquals(-1, next.nextOffset());
        assertThrows(IllegalArgumentException.class, () -> index.page(stock, 10, -1));
        assertEquals(0, index.page(stock, 10, 0, () -> false).nextOffset());
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var partial = index.page(stock, 10, 0, () -> calls.getAndIncrement() == 0);
        assertEquals(1, partial.unresolved());
        assertTrue(partial.matches().isEmpty());
    }

    @org.junit.jupiter.api.Test
    void repeatedBatchChoicesAreTestedOncePerInventorySlotAndDeadlineIsConservative() {
        var choice = mock(org.bukkit.inventory.RecipeChoice.MaterialChoice.class);
        var item = mock(org.bukkit.inventory.ItemStack.class);
        when(item.getAmount()).thenReturn(9);
        when(choice.test(item)).thenReturn(true);
        assertTrue(RecipeKnowledge.matches(
                java.util.Collections.nCopies(9, choice), new org.bukkit.inventory.ItemStack[] {item}));
        verify(choice, times(1)).test(item);
        assertFalse(RecipeKnowledge.matches(
                java.util.List.of(choice), new org.bukkit.inventory.ItemStack[] {item}, () -> false));
        assertEquals(
                RecipeKnowledge.Match.UNKNOWN,
                RecipeKnowledge.match(List.of(choice), new ItemStack[] {item}, () -> false));
        verify(choice, times(1)).test(item);
    }

    @Test
    void ingredientsAreNotDoubleCountedAndAllocationCanBacktrack() {
        ItemStack oak = mock(ItemStack.class), birch = mock(ItemStack.class);
        when(oak.getAmount()).thenReturn(1);
        when(birch.getAmount()).thenReturn(1);
        RecipeChoice any = mock(RecipeChoice.class), onlyOak = mock(RecipeChoice.class);
        when(any.test(oak)).thenReturn(true);
        when(any.test(birch)).thenReturn(true);
        when(onlyOak.test(oak)).thenReturn(true);
        assertTrue(RecipeKnowledge.matches(List.of(any, onlyOak), new ItemStack[] {oak, birch}));
        assertFalse(RecipeKnowledge.matches(List.of(onlyOak, onlyOak), new ItemStack[] {oak, birch}));
    }
}
