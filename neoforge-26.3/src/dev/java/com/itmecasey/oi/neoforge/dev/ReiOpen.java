package com.itmecasey.oi.neoforge.dev;

import com.itmecasey.oi.neoforge.compat.ViewerPages;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;

/** Only loaded when the tour runs with REI. */
final class ReiOpen {
    private ReiOpen() {
    }

    static void open(boolean chests) {
        ViewSearchBuilder search = ViewSearchBuilder.builder();
        if (chests) {
            search.addCategory(CategoryIdentifier.of("oi:chest_loot"));
        } else {
            search.addRecipesFor(EntryStacks.of(ViewerPages.stack("bandage")));
        }
        search.open();
    }
}
