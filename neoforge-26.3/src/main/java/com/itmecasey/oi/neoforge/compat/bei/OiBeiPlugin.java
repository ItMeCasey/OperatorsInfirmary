package com.itmecasey.oi.neoforge.compat.bei;

import com.itmecasey.bei.api.BeiPlugin;
import com.itmecasey.bei.api.CardPainter;
import com.itmecasey.bei.api.CustomRecipe;
import com.itmecasey.bei.api.IBeiPlugin;
import com.itmecasey.bei.api.ICategoryRegistration;
import com.itmecasey.bei.api.IRecipeRegistration;
import com.itmecasey.bei.api.RecipeCategory;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.compat.ViewerPages;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Barely Enough Items finds this class by its annotation, so only BEI loads it. */
@BeiPlugin
public class OiBeiPlugin implements IBeiPlugin {
    private RecipeCategory chests;
    private RecipeCategory info;

    @Override
    public void registerCategories(ICategoryRegistration registration) {
        RecipeCategory.Builder loot = RecipeCategory.builder(Ids.id("chest_loot")).title(Component.translatable("oi.viewer.chests")).station(ViewerPages.chestIcon())
                .size(ViewerPages.COLUMNS * 18, 20 + ViewerPages.ROWS * 18).input(0, 0);
        for (int i = 0; i < ViewerPages.COLUMNS * ViewerPages.ROWS; i++) {
            loot.output(i % ViewerPages.COLUMNS * 18, 20 + i / ViewerPages.COLUMNS * 18);
        }
        chests = loot.painter((g, recipe, mouseX, mouseY) -> g.text(Minecraft.getInstance().font, (Component) recipe.data(), 24, 5, 0xFF808080, false)).build();
        registration.register(chests);

        CardPainter text = (g, recipe, mouseX, mouseY) -> {
            @SuppressWarnings("unchecked")
            List<Component> lines = (List<Component>) recipe.data();
            for (int i = 0; i < lines.size(); i++) {
                g.text(Minecraft.getInstance().font, lines.get(i), 0, 22 + i * 10, 0xFF808080, false);
            }
        };
        info = RecipeCategory.builder(Ids.id("info")).title(Component.translatable("oi.viewer.info")).station(ViewerPages.stack("bandage")).size(160, 82)
                .input(0, 0).painter(text).build();
        registration.register(info);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (ViewerPages.Chest chest : ViewerPages.chests()) {
            CustomRecipe.Builder page = CustomRecipe.builder().id(chest.id().toString()).input(ViewerPages.chestIcon()).data(chest.title());
            chest.items().forEach(page::output);
            registration.add(chests, page.build());
        }
        for (String name : ViewerPages.names()) {
            registration.add(info, CustomRecipe.builder().id("oi:info/" + name).input(ViewerPages.stack(name)).data(ViewerPages.lines(name)).build());
        }
    }
}
