package com.itmecasey.oi.neoforge.compat.rei;

import com.itmecasey.oi.neoforge.compat.ViewerPages;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.displays.DefaultInformationDisplay;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;

/** REI: chest contents and item information. {@code OiReiEntry} carries REI's annotation. */
public class OiReiPlugin implements REIClientPlugin {
    private static final CategoryIdentifier<ChestDisplay> CHESTS = CategoryIdentifier.of("oi:chest_loot");

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new Category());
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        ViewerPages.chests().forEach(chest -> registry.add(new ChestDisplay(chest)));
        for (String name : ViewerPages.names()) {
            DefaultInformationDisplay info = DefaultInformationDisplay.createFromEntry(EntryStacks.of(ViewerPages.stack(name)), ViewerPages.stack(name).getHoverName());
            ViewerPages.lines(name).forEach(info::line);
            registry.add(info);
        }
    }

    static final class ChestDisplay extends BasicDisplay {
        /** These displays never travel, so the serializer only exists because REI asks every display for one. */
        private static final DisplaySerializer<ChestDisplay> SERIALIZER = DisplaySerializer.of(
                MapCodec.unit(() -> {
                    throw new UnsupportedOperationException("client-side only");
                }),
                StreamCodec.of((buf, display) -> {
                    throw new UnsupportedOperationException("client-side only");
                }, buf -> {
                    throw new UnsupportedOperationException("client-side only");
                }),
                false);

        final Component title;

        ChestDisplay(ViewerPages.Chest chest) {
            super(List.of(EntryIngredients.of(ViewerPages.chestIcon())), chest.items().stream().map(EntryIngredients::of).toList(), Optional.of(chest.id()));
            title = chest.title();
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return CHESTS;
        }

        @Override
        public DisplaySerializer<? extends ChestDisplay> getSerializer() {
            return SERIALIZER;
        }
    }

    private static final class Category implements DisplayCategory<ChestDisplay> {
        @Override
        public CategoryIdentifier<? extends ChestDisplay> getCategoryIdentifier() {
            return CHESTS;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("oi.viewer.chests");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(ViewerPages.chestIcon());
        }

        @Override
        public int getDisplayHeight() {
            return ViewerPages.ROWS * 18 + 20;
        }

        @Override
        public int getDisplayWidth(ChestDisplay display) {
            return ViewerPages.COLUMNS * 18 + 8;
        }

        @Override
        public List<Widget> setupDisplay(ChestDisplay display, Rectangle bounds) {
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            widgets.add(Widgets.createLabel(new Point(bounds.x + 5, bounds.y + 5), display.title).leftAligned());
            for (int i = 0; i < display.getOutputEntries().size(); i++) {
                widgets.add(Widgets.createSlot(new Point(bounds.x + 5 + i % ViewerPages.COLUMNS * 18, bounds.y + 17 + i / ViewerPages.COLUMNS * 18))
                        .entries(display.getOutputEntries().get(i)).markOutput());
            }
            return widgets;
        }
    }
}
