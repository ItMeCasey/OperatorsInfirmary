package com.itmecasey.oi.neoforge.dev;

import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.compat.ViewerPages;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

/** Development only: keeps JEI's runtime so that the tour can open its pages. */
@JeiPlugin
public class JeiOpen implements IModPlugin {
    private static IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return Ids.id("dev_tour");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime available) {
        runtime = available;
    }

    static void open(boolean chests) {
        if (chests) {
            runtime.getRecipesGui().showTypes(List.of(IRecipeType.create(Ids.id("chest_loot"), ViewerPages.Chest.class)));
        } else {
            runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory()
                    .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, ViewerPages.stack("bandage")));
        }
    }
}
